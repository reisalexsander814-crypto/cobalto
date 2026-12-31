package io.github.reisalexsander814_crypto.cobalto

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import xos.nucleo.formatarBytes

/** O que mudou nesta versão, mostrado uma vez a quem atualizou. */
val NOVIDADES = listOf(
    "O emulador agora é parte do X-OS: sem ícone separado, e os programas abrem por cima dele",
    "Preparar emulação: um toque e o X-OS olha o celular, instala e ajusta tudo sozinho",
    "Loja: Steam, jogos e aplicativos para instalar com um toque",
    "Barra de tarefas no centro e menu iniciar com Fixado e Recomendações, como em um PC",
    "Toque em um arquivo .exe no Explorador para abrir",
    "Não quer mais o emulador? Remova em Emulação; o X-OS continua normal",
)

@Composable
fun JanelaDeNovidades(sistema: Sistema) = DialogoPC(
    "Novidades do X-OS", sistema::fecharNovidades,
    botoes = {
        BotaoPC("Fechar", "fechar-novidades", aoTocar = sistema::fecharNovidades)
        BotaoPC("Abrir Emulação", "novidades-emulacao", principal = true) { sistema.fecharNovidades(); sistema.abrir(Programa.WINDOWS) }
    },
) { Lista(NOVIDADES) }

@Composable
fun OfertaDeAtualizacao(v: VersaoNova, sistema: Sistema) = DialogoPC(
    "X-OS ${v.nome} disponível", sistema.atualizador::agoraNao,
    botoes = {
        BotaoPC("Agora não", "atualizar-depois", aoTocar = sistema.atualizador::agoraNao)
        BotaoPC("Atualizar", "atualizar-agora", principal = true) {
            sistema.atualizador.aceitarOferta()
            sistema.abrirConfiguracoes("ATUALIZACAO")
            sistema.atualizador.baixar(v)
        }
    },
) { Lista(v.novidades + "Seus arquivos continuam no lugar. O X-OS fecha sozinho para trocar a versão: depois é só abrir de novo.") }

@Composable
private fun Lista(itens: List<String>) = Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
    itens.forEach { Text("• $it", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
fun AjustesDeAtualizacao(sistema: Sistema, contexto: Context) {
    val a = sistema.atualizador
    val c = sistema.configuracoes
    Par("Versão instalada", contexto.packageManager.getPackageInfo(contexto.packageName, 0).versionName.orEmpty())
    Opcao("Avisar quando houver versão nova", c.avisarAtualizacao) { c.avisarAtualizacao = it }
    when (val e = a.estado) {
        EstadoDaAtualizacao.Parado -> Unit
        EstadoDaAtualizacao.Procurando -> Texto("Procurando…")
        EstadoDaAtualizacao.EmDia -> Text("O X-OS está em dia.", Modifier.testTag("em-dia"), color = MaterialTheme.colorScheme.sucesso, style = MaterialTheme.typography.bodyMedium)
        is EstadoDaAtualizacao.Disponivel -> {
            Text("Versão ${e.versao.nome} disponível, ${formatarBytes(e.versao.tamanho)}", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
            Lista(e.versao.novidades)
            BotaoPC("Baixar e instalar", "baixar-atualizacao", principal = true) { a.baixar(e.versao) }
        }
        is EstadoDaAtualizacao.Baixando -> { Texto("Baixando a versão ${e.versao.nome}…"); LinearProgressIndicator({ e.fracao.coerceIn(0f, 1f) }) }
        is EstadoDaAtualizacao.Pronta -> {
            Texto("A versão ${e.versao.nome} foi baixada e conferida.")
            e.motivo?.let { Text(it, Modifier.testTag("motivo-da-instalacao"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium) }
            BotaoPC("Instalar", "instalar-atualizacao", principal = true) { a.instalar(e.versao, e.arquivo) }
        }
        is EstadoDaAtualizacao.Instalando -> {
            Texto("Instalando a versão ${e.versao.nome}. O X-OS vai fechar sozinho: abra de novo em seguida.")
            LinearProgressIndicator()
        }
        is EstadoDaAtualizacao.Falhou -> Aviso(e.motivo)
    }
    BotaoPC("Procurar agora", "procurar-atualizacao") { a.procurar() }
    Texto("O X-OS consulta só o repositório do projeto no GitHub e não envia dados seus. Nada é instalado sem você tocar em Atualizar.")
}
