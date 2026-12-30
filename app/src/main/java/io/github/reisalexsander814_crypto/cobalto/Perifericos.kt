package io.github.reisalexsander814_crypto.cobalto

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.input.InputManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.CombinedVibration
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import xos.nucleo.RegistroDePeriferico
import xos.nucleo.TipoDePeriferico
import xos.nucleo.anotar
import xos.nucleo.nomeDaClasseUsb
import xos.nucleo.posicaoDoEixo

/** Teclado, mouse ou controle reconhecido pelo Android. [conexao] só afirma USB quando o mesmo aparelho aparece na lista USB. */
data class Periferico(val id: Int, val chave: String, val nome: String, val tipos: List<TipoDePeriferico>, val conexao: String, val bateria: Int?, val vibra: Boolean, val eixos: Int)

data class DispositivoUsb(val chave: String, val nome: String, val classes: List<Int>)

/** Um eixo do controle durante o teste. [fracao] vai de 0 a 1 e serve só para a barra. */
data class LeituraDeEixo(val nome: String, val valor: Float, val fracao: Float)

/** Lista os periféricos, guarda o histórico e recebe os eventos do teste. Usar na linha principal. */
class Perifericos(private val contexto: Context, private val aoConectar: (nome: String, tipos: String) -> Unit) {
    private val dados = contexto.getSharedPreferences("perifericos", Context.MODE_PRIVATE)
    private val entrada = contexto.getSystemService(InputManager::class.java)
    private val usb: UsbManager? = contexto.getSystemService(UsbManager::class.java)

    var conectados by mutableStateOf<List<Periferico>>(emptyList())
        private set
    var dispositivosUsb by mutableStateOf<List<DispositivoUsb>>(emptyList())
        private set
    var historico by mutableStateOf(lerHistorico())
        private set

    // region Teste. Nada daqui é guardado: teclas podem ser senhas.
    var testando by mutableStateOf(false)
        private set
    val teclas = mutableStateListOf<String>()
    val pressionadas = mutableStateMapOf<Int, String>()
    val eixos = mutableStateMapOf<Int, LeituraDeEixo>()
    var totalDeTeclas by mutableIntStateOf(0)
        private set
    var mouse by mutableStateOf<String?>(null)
        private set
    var botoesDoMouse by mutableStateOf("nenhum")
        private set
    var rolagem by mutableStateOf(0f)
        private set
    // endregion

    private val ouvinte = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(id: Int) = atualizar()
        override fun onInputDeviceRemoved(id: Int) = atualizar()
        override fun onInputDeviceChanged(id: Int) = atualizar()
    }
    private val ouvinteUsb = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = atualizar()
    }

    init {
        // O que já estava ligado entra na lista sem aviso; daqui em diante, cada conexão avisa.
        atualizar(avisar = false)
        entrada.registerInputDeviceListener(ouvinte, Handler(Looper.getMainLooper()))
        val quando = IntentFilter(UsbManager.ACTION_USB_DEVICE_ATTACHED).apply { addAction(UsbManager.ACTION_USB_DEVICE_DETACHED) }
        ContextCompat.registerReceiver(contexto, ouvinteUsb, quando, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun fechar() {
        entrada.unregisterInputDeviceListener(ouvinte)
        runCatching { contexto.unregisterReceiver(ouvinteUsb) }
    }

    fun atualizar() = atualizar(avisar = true)

    private fun atualizar(avisar: Boolean) {
        val antes = conectados.map { it.chave }.toSet()
        val usbAntes = dispositivosUsb.map { it.chave }.toSet()
        val aparelhosUsb = runCatching { usb?.deviceList?.values?.toList() }.getOrNull().orEmpty()
        dispositivosUsb = aparelhosUsb.map(::descrever)
        // Um aparelho pode aparecer em pedaços, como teclado e mouse de um mesmo receptor.
        conectados = InputDevice.getDeviceIds().toList().mapNotNull(InputDevice::getDevice).filter { it.isExternal && !it.isVirtual }
            .groupBy { chaveDe(it.vendorId, it.productId, it.name) }.mapNotNull { (chave, partes) -> descrever(chave, partes, aparelhosUsb) }
        conectados.filter { it.chave !in antes }.forEach { p ->
            val tipos = p.tipos.joinToString(" e ") { it.titulo }
            guardar(p.chave, p.nome, tipos)
            if (avisar) aoConectar(p.nome, tipos)
        }
        // Os de entrada já foram anotados acima.
        dispositivosUsb.filter { it.chave !in usbAntes && 3 !in it.classes }.forEach { u ->
            guardar(u.chave, u.nome, "USB: " + u.classes.joinToString { nomeDaClasseUsb(it) })
            if (avisar) aoConectar(u.nome, TipoDePeriferico.USB.titulo)
        }
    }

    private fun chaveDe(fabricante: Int, produto: Int, nome: String) = if (fabricante == 0 && produto == 0) nome else "%04x:%04x".format(fabricante, produto)

    private fun descrever(chave: String, partes: List<InputDevice>, usb: List<UsbDevice>): Periferico? {
        val tipos = partes.flatMap(::tiposDe).distinct().sorted()
        if (tipos.isEmpty()) return null
        val d = partes.first()
        val porCabo = usb.any { it.vendorId == d.vendorId && it.productId == d.productId }
        return Periferico(
            d.id, chave, d.name, tipos, if (porCabo) "USB, por cabo ou receptor" else "Bluetooth ou outra; o Android não informa qual",
            partes.firstNotNullOfOrNull(::bateriaDe), partes.any(::vibra), partes.sumOf { p -> p.motionRanges.count { it.isFromSource(InputDevice.SOURCE_JOYSTICK) } },
        )
    }

    private fun tiposDe(d: InputDevice): List<TipoDePeriferico> = buildList {
        val controle = d.supportsSource(InputDevice.SOURCE_GAMEPAD) || d.supportsSource(InputDevice.SOURCE_JOYSTICK)
        if (controle) add(TipoDePeriferico.CONTROLE)
        if (d.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC && !controle) add(TipoDePeriferico.TECLADO)
        if (d.supportsSource(InputDevice.SOURCE_MOUSE) && !controle) add(TipoDePeriferico.MOUSE)
        if (d.supportsSource(InputDevice.SOURCE_TOUCHPAD) && !controle) add(TipoDePeriferico.TOUCHPAD)
        if (d.supportsSource(InputDevice.SOURCE_STYLUS)) add(TipoDePeriferico.CANETA)
    }

    private fun bateriaDe(d: InputDevice): Int? = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) null else
        runCatching { d.batteryState.takeIf { it.isPresent && !it.capacity.isNaN() }?.let { (it.capacity * 100).toInt() } }.getOrNull()

    private fun vibra(d: InputDevice): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && d.vibratorManager.vibratorIds.isNotEmpty()

    fun vibrar(p: Periferico) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        InputDevice.getDevice(p.id)?.vibratorManager?.vibrate(CombinedVibration.createParallel(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE)))
    }

    private fun descrever(u: UsbDevice): DispositivoUsb {
        val classes = (listOf(u.deviceClass) + (0 until u.interfaceCount).map { u.getInterface(it).interfaceClass }).filter { it != 0 && it != 239 }.distinct()
        val nome = listOfNotNull(u.manufacturerName, u.productName).joinToString(" ").trim().ifEmpty { "Dispositivo sem nome" }
        return DispositivoUsb(chaveDe(u.vendorId, u.productId, nome), nome, classes)
    }

    // region Histórico

    private fun lerHistorico() = dados.getString("historico", null).orEmpty().lines().mapNotNull(RegistroDePeriferico::ler)
    private fun guardar(chave: String, nome: String, tipos: String) = gravar(historico.anotar(chave, nome, tipos, System.currentTimeMillis()))
    private fun gravar(lista: List<RegistroDePeriferico>) {
        historico = lista
        dados.edit().putString("historico", lista.joinToString("\n") { it.gravar() }).apply()
    }

    fun limparHistorico() = gravar(emptyList())
    fun reler() { historico = lerHistorico() }

    // endregion
    // region Teste

    fun comecarTeste() {
        teclas.clear(); pressionadas.clear(); eixos.clear()
        totalDeTeclas = 0; mouse = null; botoesDoMouse = "nenhum"; rolagem = 0f
        testando = true
    }

    fun pararTeste() {
        testando = false
        pressionadas.clear()
    }

    /** Só aceita aparelhos externos: volume e Voltar do celular continuam funcionando. */
    fun receberTecla(e: KeyEvent): Boolean = (e.device?.isExternal == true).also { if (it) anotarTecla(e) }

    internal fun anotarTecla(e: KeyEvent) {
        val nome = KeyEvent.keyCodeToString(e.keyCode).removePrefix("KEYCODE_").replace('_', ' ')
        when (e.action) {
            KeyEvent.ACTION_DOWN -> {
                pressionadas[e.keyCode] = nome
                if (e.repeatCount == 0) {
                    totalDeTeclas++
                    teclas.add(0, nome)
                    if (teclas.size > ULTIMAS) teclas.removeAt(teclas.lastIndex)
                }
            }
            KeyEvent.ACTION_UP -> pressionadas.remove(e.keyCode)
        }
    }

    /** Devolve verdadeiro para os analógicos, que senão moveriam a seleção da tela. O mouse só é observado. */
    fun receberMovimento(e: MotionEvent): Boolean {
        if (e.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK)) {
            e.device?.motionRanges?.filter { it.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK) }?.forEach { r ->
                val v = e.getAxisValue(r.axis)
                eixos[r.axis] = LeituraDeEixo(nomeDoEixo(r.axis), v, posicaoDoEixo(v, r.min, r.max))
            }
            return true
        }
        if (e.isFromSource(InputDevice.SOURCE_MOUSE) || e.getToolType(0) == MotionEvent.TOOL_TYPE_MOUSE) {
            mouse = "${e.x.toInt()} x ${e.y.toInt()}"
            if (e.actionMasked == MotionEvent.ACTION_SCROLL) rolagem += e.getAxisValue(MotionEvent.AXIS_VSCROLL)
            botoesDoMouse = BOTOES.filter { e.buttonState and it.first != 0 }.joinToString { it.second }.ifEmpty { "nenhum" }
        }
        return false
    }

    private fun nomeDoEixo(eixo: Int) = when (eixo) {
        MotionEvent.AXIS_X -> "Analógico esquerdo, horizontal"
        MotionEvent.AXIS_Y -> "Analógico esquerdo, vertical"
        MotionEvent.AXIS_Z -> "Analógico direito, horizontal"
        MotionEvent.AXIS_RZ -> "Analógico direito, vertical"
        MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE -> "Gatilho esquerdo"
        MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS -> "Gatilho direito"
        MotionEvent.AXIS_HAT_X -> "Direcional, horizontal"
        MotionEvent.AXIS_HAT_Y -> "Direcional, vertical"
        else -> "Eixo " + MotionEvent.axisToString(eixo).removePrefix("AXIS_")
    }

    // endregion

    /** Para o relatório: só modelos, sem endereço nem número de série. */
    fun resumo(): List<String> = buildList {
        add("\nPERIFÉRICOS LIGADOS AGORA")
        conectados.forEach { add("- ${it.nome}: ${it.tipos.joinToString(" e ") { t -> t.titulo }}. ${it.conexao}") }
        dispositivosUsb.forEach { add("- USB ${it.nome}: ${it.classes.joinToString { c -> nomeDaClasseUsb(c) }}") }
        if (conectados.isEmpty() && dispositivosUsb.isEmpty()) add("Nenhum")
        add("Já usados: " + historico.joinToString { "${it.nome} (${it.tipos})" }.ifEmpty { "nenhum" })
    }

    private companion object {
        const val ULTIMAS = 12
        val BOTOES = listOf(
            MotionEvent.BUTTON_PRIMARY to "esquerdo", MotionEvent.BUTTON_SECONDARY to "direito", MotionEvent.BUTTON_TERTIARY to "meio",
            MotionEvent.BUTTON_BACK to "voltar", MotionEvent.BUTTON_FORWARD to "avançar",
        )
    }
}
