package xos.monitor

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.view.Display
import xos.nucleo.FichaDoAparelho
import xos.nucleo.GrupoDeLeituras
import xos.nucleo.Leitura
import xos.nucleo.Medida
import xos.nucleo.TempoDeCpu
import xos.nucleo.VersaoGrafica
import xos.nucleo.formatarBytes
import xos.nucleo.formatarDecimal
import xos.nucleo.formatarDuracao
import xos.nucleo.interpretarMemoriaVirtual
import xos.nucleo.interpretarTempoDeCpu
import xos.nucleo.ler
import xos.nucleo.taxaPorSegundo
import java.io.File

/**
 * Lê o aparelho só por fontes que o Android libera a um aplicativo comum. Guarda a amostra
 * anterior para calcular taxas, por isso cada tela usa a sua própria instância.
 * Chamar fora da linha principal.
 */
class MonitorDeHardware(private val contexto: Context) {

    private class Amostra(
        val ms: Long, val cpuDoApp: Long, val recebidos: Long, val enviados: Long,
        val cpuTotal: TempoDeCpu?,
    )

    private var anterior: Amostra? = null

    private companion object { const val MENOR_FREQUENCIA_KHZ = 10_000L }

    /** Retrato rápido, para comparar antes e depois. */
    fun medir(): Medida {
        val m = ActivityManager.MemoryInfo().also { contexto.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        val b = contexto.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val nivel = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val escala = b?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return Medida(
            em = System.currentTimeMillis(),
            bateria = if (nivel < 0 || escala <= 0) null else nivel * 100 / escala,
            carregando = (b?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0,
            temperatura = b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE }?.let { it / 10.0 },
            ramLivre = m.availMem, ramTotal = m.totalMem, ramDoXos = Debug.getPss() * 1024,
            calor = runCatching { contexto.getSystemService(PowerManager::class.java).currentThermalStatus }.getOrNull(),
        )
    }

    @Synchronized
    fun lerTudo(): List<GrupoDeLeituras> {
        val agora = Amostra(
            SystemClock.elapsedRealtime(), Process.getElapsedCpuTime(),
            TrafficStats.getTotalRxBytes(), TrafficStats.getTotalTxBytes(),
            runCatching { File("/proc/stat").useLines { interpretarTempoDeCpu(it.first()) } }.getOrNull(),
        )
        val antes = anterior
        anterior = agora
        return listOf(
            GrupoDeLeituras("Processador", processador(antes, agora)),
            GrupoDeLeituras("Memória", memoria()),
            GrupoDeLeituras("Armazenamento", armazenamento()),
            GrupoDeLeituras("Bateria", bateria()),
            GrupoDeLeituras("Temperatura", temperatura()),
            GrupoDeLeituras("Rede", rede(antes, agora)),
            GrupoDeLeituras("GPU", gpu()),
            GrupoDeLeituras("Tela", tela()),
            GrupoDeLeituras("Recursos", recursos),
            GrupoDeLeituras("Aparelho", aparelho()),
        )
    }

    private fun processador(antes: Amostra?, agora: Amostra): List<Leitura> = buildList {
        val nucleos = Runtime.getRuntime().availableProcessors()
        // Desde o Android 8 o sistema nega /proc/stat a aplicativos comuns; onde liberar, usamos.
        add(ler("Uso total", "/proc/stat", "O Android não permite que aplicativos leiam o uso total da CPU") {
            val fatia = agora.cpuTotal?.usoDesde(antes?.cpuTotal) ?: return@ler null
            Leitura.Disponivel("Uso total", "${formatarDecimal(fatia * 100.0)} %", "/proc/stat", fatia)
        })
        add(ler("Uso pelo X-OS", "Process.getElapsedCpuTime", "Aguardando a segunda amostra") {
            antes?.takeIf { agora.ms > it.ms }?.let {
                val uso = (agora.cpuDoApp - it.cpuDoApp).toFloat() / (agora.ms - it.ms) / nucleos
                Leitura.Disponivel(
                    "Uso pelo X-OS", "${formatarDecimal(uso * 100.0)} % da capacidade total",
                    "Process.getElapsedCpuTime", uso.coerceIn(0f, 1f),
                )
            }
        })
        repeat(nucleos) { n ->
            val pasta = "/sys/devices/system/cpu/cpu$n/cpufreq"
            add(ler("Núcleo $n", "$pasta/scaling_cur_freq", "O aparelho não informou uma frequência válida") {
                val atual = File(pasta, "scaling_cur_freq").readText().trim().toLong()
                val maxima = runCatching { File(pasta, "cpuinfo_max_freq").readText().trim().toLong() }.getOrNull()
                // Emuladores informam valores como 1 kHz. Não são medidas reais.
                if (atual < MENOR_FREQUENCIA_KHZ) return@ler null
                val texto = "${atual / 1000} MHz" + (maxima?.let { " de ${it / 1000} MHz" } ?: "")
                Leitura.Disponivel(
                    "Núcleo $n", texto, "$pasta/scaling_cur_freq",
                    maxima?.takeIf { it > 0 }?.let { (atual.toFloat() / it).coerceIn(0f, 1f) },
                )
            })
        }
    }

    private fun memoria(): List<Leitura> {
        val m = ActivityManager.MemoryInfo()
        contexto.getSystemService(ActivityManager::class.java).getMemoryInfo(m)
        val usada = m.totalMem - m.availMem
        return listOf(
            Leitura.Disponivel(
                "RAM em uso", "${formatarBytes(usada)} de ${formatarBytes(m.totalMem)}",
                "ActivityManager.MemoryInfo", usada.toFloat() / m.totalMem,
            ),
            ler("Memória virtual em uso", "/proc/meminfo", "Este aparelho não usa ou não informa memória virtual") {
                interpretarMemoriaVirtual(File("/proc/meminfo").readText())?.let { v ->
                    val emUso = v.total - v.livre
                    Leitura.Disponivel(
                        "Memória virtual em uso", "${formatarBytes(emUso)} de ${formatarBytes(v.total)}, mais lenta que a RAM",
                        "/proc/meminfo", emUso.toFloat() / v.total,
                    )
                }
            },
            Leitura.Disponivel(
                "Pressão de memória", if (m.lowMemory) "Alta: o Android pode fechar aplicativos" else "Normal",
                "ActivityManager.MemoryInfo.lowMemory",
            ),
            Leitura.Disponivel("RAM usada pelo X-OS", formatarBytes(Debug.getPss() * 1024), "Debug.getPss"),
        )
    }

    private fun armazenamento(): List<Leitura> = listOf(
        ler("Espaço interno em uso", "StatFs") {
            val s = StatFs(contexto.filesDir.path)
            val usado = s.totalBytes - s.availableBytes
            Leitura.Disponivel(
                "Espaço interno em uso", "${formatarBytes(usado)} de ${formatarBytes(s.totalBytes)}",
                "StatFs", usado.toFloat() / s.totalBytes,
            )
        },
    )

    private fun bateria(): List<Leitura> {
        val origem = "ACTION_BATTERY_CHANGED"
        val i = contexto.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return listOf(Leitura.Indisponivel("Bateria", "O Android não informou o estado", origem))
        fun campo(chave: String) = i.getIntExtra(chave, -1)
        return buildList {
            add(ler("Carga", origem) {
                val nivel = campo(BatteryManager.EXTRA_LEVEL)
                val escala = campo(BatteryManager.EXTRA_SCALE)
                if (nivel < 0 || escala <= 0) null
                else Leitura.Disponivel("Carga", "${nivel * 100 / escala} %", origem, nivel.toFloat() / escala)
            })
            add(ler("Situação", origem) {
                when (campo(BatteryManager.EXTRA_STATUS)) {
                    BatteryManager.BATTERY_STATUS_CHARGING -> "Carregando"
                    BatteryManager.BATTERY_STATUS_DISCHARGING -> "Descarregando"
                    BatteryManager.BATTERY_STATUS_FULL -> "Cheia"
                    BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Conectada, sem carregar"
                    else -> null
                }?.let { Leitura.Disponivel("Situação", it, origem) }
            })
            add(ler("Tempo para carregar", "BatteryManager.computeChargeTimeRemaining", "Só aparece durante a carga") {
                contexto.getSystemService(BatteryManager::class.java).computeChargeTimeRemaining().takeIf { it > 0 }?.let {
                    Leitura.Disponivel(
                        "Tempo para carregar", formatarDuracao(it / 1000),
                        "BatteryManager.computeChargeTimeRemaining", estimativa = true,
                    )
                }
            })
            add(ler("Tensão", origem) {
                campo(BatteryManager.EXTRA_VOLTAGE).takeIf { it > 0 }
                    ?.let { Leitura.Disponivel("Tensão", "$it mV", origem) }
            })
            add(ler("Saúde informada pelo Android", origem) {
                when (campo(BatteryManager.EXTRA_HEALTH)) {
                    BatteryManager.BATTERY_HEALTH_GOOD -> "Boa"
                    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Superaquecida"
                    BatteryManager.BATTERY_HEALTH_DEAD -> "Esgotada"
                    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Tensão acima do normal"
                    BatteryManager.BATTERY_HEALTH_COLD -> "Fria demais"
                    else -> null
                }?.let { Leitura.Disponivel("Saúde informada pelo Android", it, origem) }
            })
            add(ler("Ciclos de carga", "EXTRA_CYCLE_COUNT", "Disponível só no Android 14 ou superior, se o fabricante informar") {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) null
                else campo(BatteryManager.EXTRA_CYCLE_COUNT).takeIf { it > 0 }
                    ?.let { Leitura.Disponivel("Ciclos de carga", "$it", "EXTRA_CYCLE_COUNT") }
            })
        }
    }

    /** Cada temperatura leva o nome do próprio sensor. A da bateria nunca é tratada como a da CPU. */
    private fun temperatura(): List<Leitura> = buildList {
        val origem = "ACTION_BATTERY_CHANGED"
        add(ler("Bateria", origem) {
            contexto.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                ?.takeIf { it != Int.MIN_VALUE }
                ?.let { Leitura.Disponivel("Bateria", "${formatarDecimal(it / 10.0)} °C", origem) }
        })
        val zonas = File("/sys/class/thermal").listFiles { f -> f.name.startsWith("thermal_zone") }.orEmpty()
            .mapNotNull { z ->
                runCatching {
                    val tipo = File(z, "type").readText().trim()
                    val bruto = File(z, "temp").readText().trim().toLong()
                    // O kernel usa milésimos de grau. Fora desta faixa o sensor não é confiável.
                    if (bruto !in 1_000..150_000) null
                    else Leitura.Disponivel("Sensor $tipo", "${formatarDecimal(bruto / 1000.0)} °C", "${z.path}/temp")
                }.getOrNull()
            }
        if (zonas.isEmpty()) {
            add(Leitura.Indisponivel(
                "Processador", "O Android não libera estes sensores para aplicativos neste aparelho",
                "/sys/class/thermal",
            ))
        } else {
            addAll(zonas)
        }
        add(ler("Limitação por calor", "PowerManager.currentThermalStatus") {
            val texto = when (contexto.getSystemService(PowerManager::class.java).currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Nenhuma"
                PowerManager.THERMAL_STATUS_LIGHT -> "Leve"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderada"
                PowerManager.THERMAL_STATUS_SEVERE -> "Severa"
                else -> "Crítica"
            }
            Leitura.Disponivel("Limitação por calor", texto, "PowerManager.currentThermalStatus")
        })
    }

    private fun rede(antes: Amostra?, agora: Amostra): List<Leitura> = buildList {
        add(ler("Conexão", "ConnectivityManager") {
            val cm = contexto.getSystemService(ConnectivityManager::class.java)
            val c = cm.getNetworkCapabilities(cm.activeNetwork)
            val texto = when {
                c == null -> "Sem conexão"
                c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Dados móveis"
                c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Cabo"
                else -> "Outra"
            }
            val internet = when {
                c == null -> ""
                c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> ", com internet"
                else -> ", internet não confirmada"
            }
            Leitura.Disponivel("Conexão", texto + internet, "ConnectivityManager")
        })
        fun velocidade(nome: String, origem: String, de: Long?, ate: Long) =
            ler(nome, origem, "Aguardando a segunda amostra") {
                if (de == null || ate < 0) null
                else taxaPorSegundo(de, ate, agora.ms - antes!!.ms)
                    ?.let { Leitura.Disponivel(nome, "${formatarBytes(it)}/s", origem) }
            }
        add(velocidade("Recebendo", "TrafficStats.getTotalRxBytes", antes?.recebidos, agora.recebidos))
        add(velocidade("Enviando", "TrafficStats.getTotalTxBytes", antes?.enviados, agora.enviados))
    }

    /** Os dados que entram nas notas de capacidade. */
    fun ficha(): FichaDoAparelho {
        val m = ActivityManager.MemoryInfo().also { contexto.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        val gpu = LeitorDaGpu.dados.getOrNull()
        return FichaDoAparelho(
            m.totalMem, StatFs(contexto.filesDir.path).availableBytes, Runtime.getRuntime().availableProcessors(), maioresFrequencias().maxOrNull(),
            Build.SUPPORTED_64_BIT_ABIS.isNotEmpty(), gpu?.nome, vulkan(), gpu?.texturasDePc,
        )
    }

    /** Frequência máxima de cada núcleo, em MHz. Vazia se o aparelho não liberar ou for emulador. */
    private fun maioresFrequencias(): List<Int> = (0 until Runtime.getRuntime().availableProcessors()).mapNotNull { n ->
        runCatching { File("/sys/devices/system/cpu/cpu$n/cpufreq/cpuinfo_max_freq").readText().trim().toLong() }.getOrNull()?.takeIf { it >= MENOR_FREQUENCIA_KHZ }?.let { (it / 1000).toInt() }
    }

    private fun recurso(nome: String): Int? = contexto.packageManager.systemAvailableFeatures.find { it.name == nome }?.version

    private fun vulkan(): VersaoGrafica? = recurso(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION)?.let(VersaoGrafica::doVulkan)

    private fun gpu(): List<Leitura> = identidadeDaGpu + Leitura.Indisponivel(
        "Uso, frequência e temperatura", "O Android não oferece essa informação a aplicativos", "sem API pública",
    )

    private val identidadeDaGpu: List<Leitura> by lazy {
        fun doDriver(nome: String, origem: String, valor: (DadosDaGpu) -> String) = ler(nome, origem) {
            valor(LeitorDaGpu.dados.getOrThrow()).takeIf { it.isNotBlank() }?.let { Leitura.Disponivel(nome, it, origem) }
        }
        listOf(
            doDriver("Nome", "GL_RENDERER") { it.nome },
            doDriver("Fabricante", "GL_VENDOR") { it.fabricante },
            doDriver("OpenGL ES e driver", "GL_VERSION") { it.versao },
            ler("Vulkan", "FEATURE_VULKAN_HARDWARE_VERSION", "O aparelho não declara suporte a Vulkan") {
                vulkan()?.let { Leitura.Disponivel("Vulkan", "$it", "FEATURE_VULKAN_HARDWARE_VERSION") }
            },
            doDriver("Maior textura", "GL_MAX_TEXTURE_SIZE") { "${it.maiorTextura} x ${it.maiorTextura}" },
            doDriver("Texturas de PC (S3TC)", "GL_EXTENSIONS") { if (it.texturasDePc) "Aceita direto" else "Não aceita; precisam ser convertidas" },
        )
    }

    private fun tela(): List<Leitura> {
        val origem = "Display.Mode"
        return listOf(
            ler("Resolução", origem) {
                visor()?.mode?.let { Leitura.Disponivel("Resolução", "${it.physicalWidth} x ${it.physicalHeight}", origem) }
            },
            ler("Taxa de atualização agora", origem) {
                visor()?.let { Leitura.Disponivel("Taxa de atualização agora", "${formatarDecimal(it.refreshRate.toDouble(), 0)} Hz", "Display.getRefreshRate") }
            },
            ler("Taxas aceitas", origem) {
                visor()?.supportedModes?.map { Math.round(it.refreshRate) }?.distinct()?.sorted()?.joinToString()?.let { Leitura.Disponivel("Taxas aceitas", "$it Hz", origem) }
            },
            Leitura.Disponivel("Densidade", "${contexto.resources.configuration.densityDpi} dpi", "Configuration.densityDpi"),
        )
    }

    private fun visor(): Display? = contexto.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)

    /** O que o aparelho declara ter. Não muda com o X-OS aberto. */
    private val recursos: List<Leitura> by lazy {
        val origem = "PackageManager"
        fun tem(nome: String, chave: String) = Leitura.Disponivel(nome, if (contexto.packageManager.hasSystemFeature(chave)) "Sim" else "Não declarado", origem)
        listOf(
            tem("USB OTG (modo host)", PackageManager.FEATURE_USB_HOST),
            tem("Bluetooth de baixa energia", PackageManager.FEATURE_BLUETOOTH_LE),
            tem("Controles de jogo", PackageManager.FEATURE_GAMEPAD),
            tem("Som de baixa latência", PackageManager.FEATURE_AUDIO_LOW_LATENCY),
            ler("Sensores", "SensorManager") {
                val sm = contexto.getSystemService(SensorManager::class.java)
                val nomes = listOf(
                    Sensor.TYPE_ACCELEROMETER to "acelerômetro", Sensor.TYPE_GYROSCOPE to "giroscópio", Sensor.TYPE_MAGNETIC_FIELD to "bússola",
                    Sensor.TYPE_LIGHT to "luz", Sensor.TYPE_PROXIMITY to "proximidade",
                ).filter { sm.getDefaultSensor(it.first) != null }.map { it.second }
                Leitura.Disponivel("Sensores", nomes.joinToString().ifEmpty { "Nenhum dos principais" }, "SensorManager")
            },
            ler("Máquina virtual (KVM)", "/dev/kvm") {
                // Só importa se um aplicativo comum pode abrir. Existir não basta.
                Leitura.Disponivel("Máquina virtual (KVM)", if (File("/dev/kvm").canWrite()) "Liberada" else "Não liberada a aplicativos", "/dev/kvm")
            },
        )
    }

    private fun aparelho(): List<Leitura> = buildList {
        add(Leitura.Disponivel("Modelo", "${Build.MANUFACTURER} ${Build.MODEL}", "Build.MODEL"))
        add(Leitura.Disponivel("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", "Build.VERSION"))
        add(ler("Processador", "Build.SOC_MODEL", "Disponível só no Android 12 ou superior") {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || Build.SOC_MODEL == Build.UNKNOWN) null
            else Leitura.Disponivel("Processador", "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}", "Build.SOC_MODEL")
        })
        add(ler("Núcleos", "cpuinfo_max_freq", "O aparelho não informou as frequências") {
            maioresFrequencias().takeIf { it.isNotEmpty() }?.groupingBy { it }?.eachCount()?.toSortedMap(reverseOrder())
                ?.map { (mhz, n) -> "$n de até $mhz MHz" }?.joinToString()?.let { Leitura.Disponivel("Núcleos", it, "cpuinfo_max_freq") }
        })
        add(Leitura.Disponivel("Arquitetura", Build.SUPPORTED_ABIS.joinToString(), "Build.SUPPORTED_ABIS"))
        add(Leitura.Disponivel("Correção de segurança", Build.VERSION.SECURITY_PATCH, "Build.VERSION.SECURITY_PATCH"))
        add(Leitura.Disponivel(
            "Ligado há", formatarDuracao(SystemClock.elapsedRealtime() / 1000), "SystemClock.elapsedRealtime",
        ))
    }
}
