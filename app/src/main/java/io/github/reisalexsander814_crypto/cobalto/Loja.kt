package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.nucleo.Exigencia
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

enum class SecaoDaLoja(val titulo: String, val icone: Int) {
    INICIO("Início", R.drawable.ic_casa), JOGOS("Jogos", R.drawable.pc_jogos), APLICATIVOS("Aplicativos", R.drawable.pc_aplicativos), PC("Do PC", R.drawable.pc_windows),
}

/** De onde vem: a loja do Android, um instalador de Windows para o emulador, ou o site de quem faz. */
sealed interface Origem {
    data class Celular(val pacote: String) : Origem
    data class Computador(val arquivo: String, val endereco: String) : Origem
    data class Site(val endereco: String, val pacote: String? = null) : Origem
    /** Não há o que instalar aqui: só se explica. */
    data class Explicacao(val texto: String) : Origem
}

data class ItemDaLoja(val nome: String, val descricao: String, val secao: SecaoDaLoja, val origem: Origem, val destaque: Boolean = false, val exigencia: Exigencia = Exigencia.LIVRE)

/**
 * Atalhos para instalar o que a pessoa procuraria em um PC. O X-OS não hospeda nem altera nada: o que é do celular
 * vem da loja do Android, e o que é do Windows vem do endereço oficial de quem faz.
 */
class Loja(private val contexto: Context, private val escopo: CoroutineScope, private val celular: File) {
    /** Nome do que está baixando e a fração, quando o servidor informa o tamanho. */
    var baixando by mutableStateOf<Pair<String, Float?>?>(null)
        private set

    fun instalado(pacote: String): Boolean = contexto.packageManager.getLaunchIntentForPackage(pacote) != null

    fun baixar(item: ItemDaLoja, origem: Origem.Computador, aoFalhar: (String) -> Unit, aoTerminar: (File) -> Unit) {
        if (baixando != null) return
        baixando = item.nome to null
        escopo.launch {
            try {
                aoTerminar(withContext(Dispatchers.IO) { trazer(origem.endereco, origem.arquivo) { baixando = item.nome to it } })
            } catch (e: IOException) {
                aoFalhar(e.message ?: "A conexão falhou")
            } finally {
                baixando = null
            }
        }
    }

    internal fun trazer(endereco: String, nome: String, aoAndar: (Float?) -> Unit = {}): File {
        val pasta = File(celular, "X-OS/Programas")
        if (!pasta.isDirectory && !pasta.mkdirs()) throw IOException("Permita o acesso aos arquivos do celular")
        val parcial = File(pasta, "$nome.parcial")
        val c = (URL(endereco).openConnection() as HttpURLConnection).apply { connectTimeout = 20_000; readTimeout = 30_000 }
        try {
            if (c.responseCode != 200) throw IOException("O servidor respondeu ${c.responseCode}")
            val total = c.contentLengthLong
            if (total > LIMITE) throw IOException("O arquivo é maior que o esperado")
            var soma = 0L
            c.inputStream.use { e ->
                parcial.outputStream().use { s ->
                    val bloco = ByteArray(64 * 1024)
                    while (true) {
                        val n = e.read(bloco)
                        if (n < 0) break
                        soma += n
                        if (soma > LIMITE) throw IOException("O arquivo é maior que o esperado")
                        s.write(bloco, 0, n)
                        aoAndar(if (total > 0) soma.toFloat() / total else null)
                    }
                }
            }
            if (total > 0 && soma != total) throw IOException("A conexão caiu antes do fim")
            // Um site fora do ar costuma devolver uma página no lugar do programa.
            if (parcial.inputStream().use { it.read() != 'M'.code || it.read() != 'Z'.code }) throw IOException("O servidor não mandou um programa do Windows")
            val pronto = File(pasta, nome)
            if (!parcial.renameTo(pronto)) throw IOException("O arquivo não foi guardado")
            return pronto
        } finally {
            c.disconnect()
            parcial.delete()
        }
    }

    companion object {
        private const val LIMITE = 300L * 1024 * 1024

        val ITENS = listOf(
            ItemDaLoja("Steam", "O programa do PC, pelo emulador. Experimental: pode abrir com a tela preta", SecaoDaLoja.PC, Origem.Computador("SteamSetup.exe", "https://cdn.cloudflare.steamstatic.com/client/installer/SteamSetup.exe"), destaque = true, exigencia = Exigencia.EMULADOR),
            ItemDaLoja("GameNative", "Seus jogos da Steam, Epic e GOG no celular. De outros autores, com código aberto", SecaoDaLoja.PC, Origem.Site("https://github.com/utkarshdalal/GameNative/releases/latest", "app.gamenative"), destaque = true, exigencia = Exigencia.STEAM_NO_CELULAR),
            ItemDaLoja("7-Zip", "Abre arquivos compactados. Bom para testar o emulador", SecaoDaLoja.PC, Origem.Computador("7-Zip.exe", "https://www.7-zip.org/a/7z2501-x64.exe"), exigencia = Exigencia.EMULADOR),
            ItemDaLoja("Free Fire", "Garena", SecaoDaLoja.JOGOS, Origem.Celular("com.dts.freefireth"), destaque = true, exigencia = Exigencia.JOGO_DE_CELULAR),
            ItemDaLoja("Free Fire MAX", "Garena", SecaoDaLoja.JOGOS, Origem.Celular("com.dts.freefiremax"), exigencia = Exigencia.JOGO_DE_CELULAR),
            ItemDaLoja("Roblox", "Roblox Corporation", SecaoDaLoja.JOGOS, Origem.Celular("com.roblox.client"), destaque = true, exigencia = Exigencia.JOGO_DE_CELULAR),
            ItemDaLoja("Minecraft", "Mojang. É pago", SecaoDaLoja.JOGOS, Origem.Celular("com.mojang.minecraftpe"), destaque = true, exigencia = Exigencia.JOGO_DE_CELULAR),
            ItemDaLoja("Fortnite", "Epic Games", SecaoDaLoja.JOGOS, Origem.Site("https://www.fortnite.com/mobile/android", "com.epicgames.fortnite"), exigencia = Exigencia.FORTNITE),
            ItemDaLoja("PUBG Mobile", "Level Infinite", SecaoDaLoja.JOGOS, Origem.Celular("com.tencent.ig"), exigencia = Exigencia.JOGO_DE_CELULAR),
            ItemDaLoja("Steam Link", "Joga no celular o que está rodando no seu computador", SecaoDaLoja.JOGOS, Origem.Celular("com.valvesoftware.steamlink")),
            ItemDaLoja("GTA V", "Rockstar Games", SecaoDaLoja.PC, Origem.Explicacao("Instale o jogo em um computador. Nele, deixe a Steam aberta. No celular, instale o Steam Link pela Loja, na mesma rede Wi-Fi, e escolha o computador. O jogo roda lá, e aqui você vê a imagem e joga."), destaque = true, exigencia = Exigencia.TRANSMISSAO),
            ItemDaLoja("Valorant", "Riot Games", SecaoDaLoja.PC, Origem.Explicacao("Só no Windows de verdade."), exigencia = Exigencia.WINDOWS_DE_VERDADE),
            ItemDaLoja("Google Chrome", "Navegador", SecaoDaLoja.APLICATIVOS, Origem.Celular("com.android.chrome")),
            ItemDaLoja("Microsoft Edge", "Navegador", SecaoDaLoja.APLICATIVOS, Origem.Celular("com.microsoft.emmx")),
            ItemDaLoja("Steam (loja e conversa)", "Compras, biblioteca e código de entrada da sua conta", SecaoDaLoja.APLICATIVOS, Origem.Celular("com.valvesoftware.android.steam.community")),
            ItemDaLoja("Discord", "Conversa e voz", SecaoDaLoja.APLICATIVOS, Origem.Celular("com.discord"), destaque = true),
            ItemDaLoja("Spotify", "Música", SecaoDaLoja.APLICATIVOS, Origem.Celular("com.spotify.music"), destaque = true),
            ItemDaLoja("WhatsApp", "Mensagens", SecaoDaLoja.APLICATIVOS, Origem.Celular("com.whatsapp")),
            ItemDaLoja("YouTube", "Vídeos", SecaoDaLoja.APLICATIVOS, Origem.Celular("com.google.android.youtube")),
            ItemDaLoja("Twitch", "Transmissões ao vivo", SecaoDaLoja.APLICATIVOS, Origem.Celular("tv.twitch.android.app")),
            ItemDaLoja("TikTok", "Vídeos curtos", SecaoDaLoja.APLICATIVOS, Origem.Celular("com.zhiliaoapp.musically")),
            ItemDaLoja("Instagram", "Fotos e vídeos", SecaoDaLoja.APLICATIVOS, Origem.Celular("com.instagram.android")),
        )
    }
}
