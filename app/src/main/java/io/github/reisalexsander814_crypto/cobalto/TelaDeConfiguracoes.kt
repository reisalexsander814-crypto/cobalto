package io.github.reisalexsander814_crypto.cobalto

import android.Manifest
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaDeConfiguracoes(sistema: Sistema) {
    val c = sistema.configuracoes
    val contexto = LocalContext.current
    val cores = MaterialTheme.colorScheme
    val escopo = rememberCoroutineScope()
    var erro by remember { mutableStateOf<String?>(null) }
    val escolherFoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) escopo.launch {
            val r = withContext(Dispatchers.IO) { runCatching { guardarFotoDeFundo(contexto.applicationContext, uri) } }
            erro = r.exceptionOrNull()?.let { "A foto não pôde ser usada: ${it.message}" }
            if (r.isSuccess) {
                c.versaoDaFoto++
                c.fundo = Fundo.FOTO
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("configuracoes").padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        erro?.let { Aviso(it) }
        TituloDeSecao("Aparência")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Modo.entries.forEach { m -> FilterChip(c.modo == m, { c.modo = m }, { Text(m.titulo) }, Modifier.testTag("modo-${m.name}")) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Destaque.entries.forEach { d ->
                Box(
                    Modifier.size(48.dp).clickable { c.destaque = d }
                        .semantics { contentDescription = "Cor ${d.titulo}" + if (c.destaque == d) ", escolhida" else "" },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(32.dp).background(d.noEscuro, CircleShape)
                            .border(if (c.destaque == d) 3.dp else 0.dp, if (c.destaque == d) cores.onSurface else d.noEscuro, CircleShape),
                    )
                }
            }
        }
        Text("Fundo", color = cores.onSurface, style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Fundo.entries.forEach { f ->
                FilterChip(c.fundo == f, {
                    if (f == Fundo.FOTO) escolherFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    else c.fundo = f
                }, { Text(f.titulo) })
            }
        }
        Opcao("Painel de recursos na área de trabalho", c.mostrarPainel) { c.mostrarPainel = it }
        Text(
            "Segure um ícone no menu para colocá-lo na área de trabalho.",
            color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )

        TituloDeSecao("Uso")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Letra do terminal: ${c.fonteDoTerminal}", Modifier.weight(1f), color = cores.onSurface, style = MaterialTheme.typography.bodyLarge)
            TextButton({ c.fonteDoTerminal-- }, enabled = c.fonteDoTerminal > Configuracoes.FONTES.first) { Text("Menor") }
            TextButton({ c.fonteDoTerminal++ }, enabled = c.fonteDoTerminal < Configuracoes.FONTES.last) { Text("Maior") }
        }
        Opcao("Manter a tela ligada no X-OS", c.manterTelaLigada) { c.manterTelaLigada = it }

        TituloDeSecao("Permissões")
        Permissoes(sistema)

        TituloDeSecao("Atalhos de teclado")
        Atalho.entries.forEach { a ->
            Row {
                Text(a.descricao, Modifier.weight(1f), color = cores.onSurface, style = MaterialTheme.typography.bodyMedium)
                Text(a.teclas, color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        val versao = remember { contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName }
        Text("X-OS $versao", Modifier.padding(top = 16.dp), color = cores.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Opcao(texto: String, ligada: Boolean, aoMudar: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(texto, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
        Switch(ligada, aoMudar)
    }
}

/** Mostra o estado real de cada permissão e leva à tela do Android que a controla. */
@Composable
private fun Permissoes(sistema: Sistema) {
    val contexto = LocalContext.current
    // A pessoa pode mudar a permissão fora do X-OS; relê sempre que ele volta à frente.
    var leitura by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { leitura++ }
    val concedidas = remember(leitura) { lerPermissoes(contexto.packageManager, contexto.packageName) }
    val pedirAvisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        leitura++
        // Depois de duas recusas o Android não mostra mais a pergunta; resta a tela de configurações.
        if (!ok) abrirNotificacoes(sistema, contexto.packageName)
    }

    LinhaDePermissao(
        "Arquivos do celular", "Para o programa Arquivos abrir a memória do celular",
        remember(leitura) { Environment.isExternalStorageManager() },
    ) { pedirAcessoAosArquivos(sistema, contexto.packageName) }
    LinhaDePermissao(
        "Notificações", "Para o Android mostrar que há terminal ou download em segundo plano",
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || concedidas[Manifest.permission.POST_NOTIFICATIONS] == true,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && concedidas[Manifest.permission.POST_NOTIFICATIONS] != true) {
            pedirAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else abrirNotificacoes(sistema, contexto.packageName)
    }
    Text(
        "Internet, tipo de conexão, segundo plano e pedido de desinstalação são concedidos na instalação.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
    )
    TextButton({
        sistema.tentarAbrir(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null)),
            "A tela de configurações não abriu",
        )
    }) { Text("Ver todas no Android") }
}

@Composable
private fun LinhaDePermissao(nome: String, motivo: String, concedida: Boolean, aoMudar: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(nome, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
            Text(
                "${if (concedida) "Concedida" else "Não concedida"}. $motivo",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
        }
        TextButton(aoMudar) { Text(if (concedida) "Mudar" else "Permitir") }
    }
}

fun pedirAcessoAosArquivos(sistema: Sistema, pacote: String) {
    val especifica = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", pacote, null))
    // Alguns fabricantes não têm a tela por aplicativo.
    if (!sistema.tentarAbrir(especifica, "Abrindo a lista geral de permissões")) {
        sistema.tentarAbrir(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION), "Este aparelho não oferece esta permissão")
    }
}

private fun abrirNotificacoes(sistema: Sistema, pacote: String) = sistema.tentarAbrir(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pacote),
    "A tela de notificações não abriu",
)

private fun lerPermissoes(pm: PackageManager, pacote: String): Map<String, Boolean> {
    val info = pm.getPackageInfo(pacote, PackageManager.GET_PERMISSIONS)
    val estados = info.requestedPermissionsFlags ?: return emptyMap()
    return info.requestedPermissions.orEmpty().withIndex()
        .associate { (i, nome) -> nome to (estados[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0) }
}
