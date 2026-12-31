package io.github.reisalexsander814_crypto.cobalto

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xos.nucleo.ModoDeUso

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaDeConfiguracoes(sistema: Sistema) {
    val categoria = CategoriaDeAjuste.entries.find { it.name == sistema.categoria } ?: CategoriaDeAjuste.SISTEMA
    BoxWithConstraints(Modifier.fillMaxSize().testTag("configuracoes")) {
        val estreita = maxWidth < 480.dp
        Row {
            Column(
                Modifier.width(if (estreita) 46.dp else 184.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceVariant)
                    .verticalScroll(rememberScrollState()).padding(4.dp),
            ) {
                CategoriaDeAjuste.entries.forEach { c ->
                    LinhaDeCategoria(c, c == categoria, estreita) { sistema.categoria = c.name }
                }
            }
            key(categoria) {
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Text(categoria.titulo, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
                    Conteudo(categoria, sistema)
                }
            }
        }
    }
}

enum class CategoriaDeAjuste(val titulo: String, val icone: Int) {
    SISTEMA("Sistema", R.drawable.ic_monitor), ATUALIZACAO("Atualização", R.drawable.ic_recarregar), TELA("Tela", R.drawable.ic_brilho), PERSONALIZACAO("Personalização", R.drawable.ic_visualizador),
    BARRA("Barra de tarefas", R.drawable.ic_menu), APLICATIVOS("Aplicativos", R.drawable.ic_aplicativos), ARMAZENAMENTO("Armazenamento", R.drawable.ic_arquivos),
    BACKUP("Backup", R.drawable.ic_downloads), REDE("Rede e Internet", R.drawable.ic_wifi), BLUETOOTH("Bluetooth", R.drawable.ic_bluetooth), SOM("Som", R.drawable.ic_volume),
    BATERIA("Bateria", R.drawable.ic_energia), PRIVACIDADE("Privacidade e segurança", R.drawable.ic_selecionar),
    ACESSIBILIDADE("Acessibilidade", R.drawable.ic_renomear), TECLADO("Teclado e mouse", R.drawable.ic_calculadora), SOBRE("Sobre", R.drawable.ic_historico)
}

@Composable
private fun LinhaDeCategoria(c: CategoriaDeAjuste, escolhida: Boolean, soIcone: Boolean, aoTocar: () -> Unit) {
    val cores = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(6.dp)).background(if (escolhida) cores.secondaryContainer else Color.Transparent)
            .clickable(role = Role.Tab, onClick = aoTocar).semantics { contentDescription = c.titulo }.testTag("categoria-${c.name}").padding(horizontal = 9.dp),
        horizontalArrangement = if (soIcone) Arrangement.Center else Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(c.icone), null, Modifier.size(18.dp), tint = if (escolhida) cores.tertiary else cores.onSurfaceVariant)
        if (!soIcone) Text(c.titulo, color = cores.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Conteudo(categoria: CategoriaDeAjuste, sistema: Sistema) {
    val c = sistema.configuracoes
    val contexto = LocalContext.current
    fun abrirNoAndroid(acao: String) = sistema.tentarAbrir(Intent(acao), "A tela do Android não abriu")
    when (categoria) {
        CategoriaDeAjuste.SISTEMA -> {
            Text("Modo de uso", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
            Escolha(ModoDeUso.entries, c.modoDeUso, { it.titulo }, "modo-de-uso") { c.modoDeUso = it }
            Texto("${c.modoDeUso.descricao}. Vale só para o X-OS: CPU, GPU e RAM continuam sob controle do Android.")
            Dados(sistema, "Aparelho", "Memória")
            BotaoPC("Abrir Desempenho", "abrir-desempenho") { sistema.abrir(Programa.MONITOR) }
        }
        CategoriaDeAjuste.TELA -> {
            Linha("Escala da interface", "Menor mostra mais coisas; maior facilita o toque") {
                BotaoPC("-", "escala-menor", ativo = c.escala > Configuracoes.ESCALAS.first) { c.escala -= 5 }
                Text("${c.escala} %", Modifier.testTag("escala"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                BotaoPC("+", "escala-maior", ativo = c.escala < Configuracoes.ESCALAS.last) { c.escala += 5 }
            }
            Text("Orientação do X-OS", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
            Escolha(Orientacao.entries, c.orientacao, { it.titulo }, "orientacao") { c.orientacao = it }
            ControleDeBrilho(sistema)
            Opcao("Manter a tela ligada no X-OS", c.manterTelaLigada) { c.manterTelaLigada = it }
        }
        CategoriaDeAjuste.PERSONALIZACAO -> Personalizacao(sistema)
        CategoriaDeAjuste.BARRA -> {
            Texto("Programas fixados. Também dá para fixar segurando um programa na barra ou no menu iniciar.")
            Programa.entries.forEach { p ->
                Opcao(p.titulo, p.name in c.fixados) { c.fixados = if (it) c.fixados + p.name else c.fixados - p.name }
            }
        }
        CategoriaDeAjuste.APLICATIVOS -> {
            Texto("Veja, abra ou desinstale o que está no celular. Aplicativos do Android abrem em tela cheia, fora do X-OS.")
            BotaoPC("Abrir Aplicativos", "abrir-aplicativos", principal = true) { sistema.abrir(Programa.APLICATIVOS) }
            TituloDeSecao("Programas do X-OS")
            Opcao("Instalação leve: só Explorador, Navegador, Loja, Editor e Configurações", c.instalacaoLeve) { c.instalacaoLeve = it }
            if (!c.instalacaoLeve) {
                Texto("Escolha o que quer ver. Os que você tirar continuam guardados e voltam quando quiser.")
                Programa.entries.filter { it !in Configuracoes.ESSENCIAIS }.forEach { p ->
                    Opcao(p.titulo, c.mostra(p)) { c.escondidos = if (it) c.escondidos - p.name else c.escondidos + p.name }
                }
            }
        }
        CategoriaDeAjuste.ARMAZENAMENTO -> {
            Dados(sistema, "Armazenamento")
            BotaoPC("Abrir a Lixeira", "abrir-lixeira") { sistema.abrirLocal(Local.LIXEIRA) }
            BotaoPC("Armazenamento do Android", "armazenamento-android") { abrirNoAndroid(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) }
        }
        CategoriaDeAjuste.ATUALIZACAO -> AjustesDeAtualizacao(sistema, contexto)
        CategoriaDeAjuste.BACKUP -> AjustesDeBackup(sistema)
        CategoriaDeAjuste.REDE -> {
            Dados(sistema, "Rede")
            Texto("Ligar e desligar o Wi-Fi é permitido só ao Android.")
            BotaoPC("Abrir o painel de internet", "painel-internet") { abrirNoAndroid(Settings.Panel.ACTION_INTERNET_CONNECTIVITY) }
        }
        CategoriaDeAjuste.BLUETOOTH -> {
            val bluetooth by bluetoothAtual()
            Par("Bluetooth", descreverBluetooth(bluetooth))
            Texto("Teclados, mouses e controles ficam todos em Periféricos, com o teste de cada um.")
            BotaoPC("Abrir Periféricos", "abrir-perifericos", principal = true) { sistema.abrir(Programa.PERIFERICOS) }
        }
        CategoriaDeAjuste.SOM -> {
            ControleDeVolume()
            BotaoPC("Som no Android", "tela-som") { abrirNoAndroid(Settings.ACTION_SOUND_SETTINGS) }
        }
        CategoriaDeAjuste.BATERIA -> {
            Dados(sistema, "Bateria", "Temperatura")
            BotaoPC("Bateria no Android", "tela-bateria") { abrirNoAndroid(Intent.ACTION_POWER_USAGE_SUMMARY) }
        }
        CategoriaDeAjuste.PRIVACIDADE -> {
            Permissoes(sistema)
            Linha("Histórico do navegador", "Páginas guardadas: ${sistema.web.historico.size}") {
                BotaoPC("Limpar", "limpar-navegador", ativo = sistema.web.historico.isNotEmpty()) { sistema.web.limparHistorico() }
            }
            Linha("Sessões dos sites", "Sai das contas abertas no Navegador. Sites não têm acesso a câmera, microfone nem localização") {
                BotaoPC("Encerrar", "encerrar-sites") { sistema.encerrarSessoesDosSites() }
            }
            Linha("Itens recentes do menu iniciar", "Guardados: ${c.recentes.size}") {
                BotaoPC("Limpar", "limpar-recentes", ativo = c.recentes.isNotEmpty()) { c.recentes = emptyList() }
            }
        }
        CategoriaDeAjuste.ACESSIBILIDADE -> {
            Opcao("Abrir ícones com um toque", c.abrirComUmToque) { c.abrirComUmToque = it }
            Opcao("Animações", c.animacoes) { c.animacoes = it }
            if (!c.modoDeUso.animacoes) Texto("Desligadas pelo modo ${c.modoDeUso.titulo.lowercase()}, em Sistema.")
            Linha("Letra do terminal", "Tamanho ${c.fonteDoTerminal}") {
                BotaoPC("Menor", "fonte-menor", ativo = c.fonteDoTerminal > Configuracoes.FONTES.first) { c.fonteDoTerminal-- }
                BotaoPC("Maior", "fonte-maior", ativo = c.fonteDoTerminal < Configuracoes.FONTES.last) { c.fonteDoTerminal++ }
            }
        }
        CategoriaDeAjuste.TECLADO -> {
            Atalho.entries.forEach { a -> Par(a.descricao, a.teclas) }
            Texto("Com o mouse: duplo clique abre, botão direito mostra o menu e Ctrl+clique seleciona vários arquivos.")
        }
        CategoriaDeAjuste.SOBRE -> {
            val versao = remember { contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.pc_inicio), null, Modifier.size(64.dp))
                Column {
                    Text("X-OS", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineMedium)
                    Text("CORELINE", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
            Par("Versão", "$versao")
            Par("Assinatura", contexto.getString(R.string.assinatura))
            var editando by remember { mutableStateOf(false) }
            Linha("Nome do perfil", c.perfil) { BotaoPC("Mudar", "mudar-perfil") { editando = true } }
            if (editando) PedirNome("Nome do perfil", c.perfil, { c.perfil = it.trim(); editando = false }, { editando = false })
            Texto("O X-OS é um aplicativo. Ele não substitui nem modifica o Android, e ao sair tudo volta ao normal.")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Personalizacao(sistema: Sistema) {
    val c = sistema.configuracoes
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    var erro by remember { mutableStateOf<String?>(null) }
    val escolherFoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) escopo.launch {
            val r = withContext(Dispatchers.IO) { runCatching { guardarFotoDeFundo(contexto.applicationContext, uri) } }
            erro = r.exceptionOrNull()?.let { "A imagem não pôde ser usada: ${it.message}" }
            if (r.isSuccess) {
                c.versaoDaFoto++
                c.fundo = Fundo.FOTO
            }
        }
    }
    erro?.let { Aviso(it) }
    Text("Tema", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
    Escolha(Modo.entries, c.modo, { it.titulo }, "modo") { c.modo = it }
    Text("Cor de destaque", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Destaque.entries.forEach { d ->
            Box(
                Modifier.size(34.dp).background(d.cheio, RoundedCornerShape(7.dp))
                    .border(2.dp, if (c.destaque == d) MaterialTheme.colorScheme.onSurface else Color.Transparent, RoundedCornerShape(7.dp))
                    .clickable(role = Role.RadioButton) { c.destaque = d }
                    .semantics { contentDescription = "Cor ${d.titulo}" + if (c.destaque == d) ", escolhida" else "" },
            )
        }
    }
    Text("Papel de parede", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
    Escolha(Fundo.entries, c.fundo, { it.titulo }, "fundo") {
        if (it == Fundo.FOTO) escolherFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else c.fundo = it
    }
    if (c.fundo == Fundo.FOTO) {
        Texto("Preenchimento")
        Escolha(Preenchimento.entries, c.preenchimento, { it.titulo }, "preenchimento") { c.preenchimento = it }
        if (c.preenchimento == Preenchimento.PREENCHER) {
            Texto("Enquadramento")
            Escolha(Enquadramento.entries, c.enquadramento, { it.titulo }, "enquadramento") { c.enquadramento = it }
        }
    }
}

// region Peças

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T : Enum<T>> Escolha(opcoes: List<T>, atual: T, nome: (T) -> String, etiqueta: String, aoMudar: (T) -> Unit) {
    val cores = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        opcoes.forEach { o ->
            val sim = o == atual
            Box(
                Modifier.heightIn(min = 34.dp).clip(RoundedCornerShape(6.dp)).background(if (sim) cores.primaryContainer else cores.surfaceContainerHighest)
                    .clickable(role = Role.RadioButton) { aoMudar(o) }.semantics { selected = sim }.testTag("$etiqueta-${o.name}").padding(horizontal = 13.dp),
                contentAlignment = Alignment.Center,
            ) { Text(nome(o), color = if (sim) cores.onPrimaryContainer else cores.onSurface, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
internal fun Texto(t: String) = Text(t, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)

@Composable
internal fun Par(nome: String, valor: String) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(nome, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
    Text(valor, Modifier.weight(1f, fill = false), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun Linha(nome: String, detalhe: String, controles: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(nome, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
            Texto(detalhe)
        }
        controles()
    }
}

@Composable
internal fun Opcao(texto: String, ligada: Boolean, aoMudar: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { aoMudar(!ligada) }, verticalAlignment = Alignment.CenterVertically) {
        Text(texto, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
        Switch(ligada, null, Modifier.padding(vertical = 3.dp).scale(0.8f))
    }
}

/** Leituras reais do módulo de monitoramento, dos grupos pedidos, atualizadas enquanto a tela está aberta. */
@Composable
private fun Dados(sistema: Sistema, vararg grupos: String) {
    val todas by leiturasDoAparelho(sistema.configuracoes.modoDeUso.intervaloMs)
    val leituras = todas.filter { it.titulo in grupos }.flatMap { it.leituras }
    leituras.forEach { l ->
        when (l) {
            is xos.nucleo.Leitura.Disponivel -> Par(l.nome, l.valor)
            is xos.nucleo.Leitura.Indisponivel -> Par(l.nome, "Indisponível")
        }
    }
}

// endregion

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
    BotaoPC("Ver todas no Android", "ver-permissoes") {
        sistema.tentarAbrir(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null)),
            "A tela de configurações não abriu",
        )
    }
}

@Composable
private fun LinhaDePermissao(nome: String, motivo: String, concedida: Boolean, aoMudar: () -> Unit) =
    Linha(nome, "${if (concedida) "Concedida" else "Não concedida"}. $motivo") {
        BotaoPC(if (concedida) "Mudar" else "Permitir", "permissao-$nome", aoTocar = aoMudar)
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
