package io.github.reisalexsander814_crypto.cobalto

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Tudo o que o X-OS pede a outros aplicativos do celular. Eles sempre abrem fora das janelas do X-OS. */
class AplicativosDoAndroid(
    private val contexto: Context,
    private val escopo: CoroutineScope,
    private val avisos: CentralDeAvisos,
    private val aoSairDaFrente: () -> Unit,
) {
    var lista by mutableStateOf<List<AppInstalado>>(emptyList())
        private set

    /** Os ícones ocupam memória e podem ser lidos de novo. */
    fun descartar() { lista = emptyList() }

    fun carregar() {
        escopo.launch {
            lista = withContext(Dispatchers.IO) {
                val pm = contexto.packageManager
                val lado = (40 * contexto.resources.displayMetrics.density).toInt()
                val jaLidos = lista.associateBy { it.componente }
                pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                    .filter { it.activityInfo.packageName != contexto.packageName }
                    .map { r ->
                        val c = ComponentName(r.activityInfo.packageName, r.activityInfo.name)
                        jaLidos[c] ?: AppInstalado(
                            c, r.loadLabel(pm).toString(),
                            runCatching { r.loadIcon(pm).toBitmap(lado, lado).asImageBitmap() }.getOrNull(),
                            r.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                        )
                    }.sortedBy { it.nome.lowercase() }
            }
        }
    }

    /** O Android não deixa um aplicativo comum abrir outro dentro de uma janela sua: abre em tela cheia. */
    fun abrir(app: ComponentName) = tentar(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(app)
            .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        "Este aplicativo não abriu. Ele pode ter sido desinstalado",
    )

    fun abrirArquivo(arquivo: File) {
        val uri = runCatching { FileProvider.getUriForFile(contexto, "${contexto.packageName}.arquivos", arquivo) }.getOrNull()
            ?: return avisos.avisar("Arquivos", "Este arquivo não pode ser compartilhado")
        tentar(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, Sistema.tipoDe(arquivo.name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            "Nenhum aplicativo do celular abre este tipo de arquivo",
        )
    }

    /** Entrega cópias de leitura ao aplicativo que a pessoa escolher na lista do Android. */
    fun compartilhar(arquivos: List<File>) {
        val enderecos = arquivos.filter { it.isFile }.mapNotNull { f ->
            runCatching { FileProvider.getUriForFile(contexto, "${contexto.packageName}.arquivos", f) }.getOrNull()
        }
        if (enderecos.isEmpty()) return avisos.avisar("Arquivos", "Só dá para compartilhar arquivos, não pastas")
        val tipo = arquivos.map { Sistema.tipoDe(it.name) }.distinct().singleOrNull() ?: "*/*"
        val envio = if (enderecos.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, enderecos.single())
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(enderecos))
        // A permissão de leitura vai junto com a lista de itens, e vale só para o aplicativo escolhido.
        envio.setType(tipo).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).clipData =
            ClipData.newRawUri(null, enderecos.first()).apply { enderecos.drop(1).forEach { addItem(ClipData.Item(it)) } }
        tentar(Intent.createChooser(envio, null), "O Android não abriu a lista de aplicativos")
    }

    fun tentar(intencao: Intent, seFalhar: String): Boolean = try {
        aoSairDaFrente()
        contexto.startActivity(intencao.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: RuntimeException) { // ActivityNotFoundException ou SecurityException
        avisos.avisar("Não abriu", seFalhar)
        false
    }
}
