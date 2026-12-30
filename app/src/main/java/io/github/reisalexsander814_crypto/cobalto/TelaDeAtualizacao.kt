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
    "Análise do aparelho: GPU, Vulkan, tela, sensores e notas para 8 tipos de uso",
    "Ajuste recomendado para o seu celular, aplicado com um toque",
    "Periféricos: lista de teclados, mouses, controles e USB, com histórico",
    "Teste de teclas, mouse, analógicos e gatilhos em tempo real",
    "Relatório de testes com capacidade e periféricos",
)

@Composable
fun JanelaDeNovidades(sistema: Sistema) = DialogoPC(
    "Novidades do X-OS", sistema::fecharNovidades,
    botoes = {
        BotaoPC("Fechar", "fechar-novidades", aoTocar = sistema::fecharNovidades)
        BotaoPC("Ver análise", "novidades-analise", principal = true) { sistema.fecharNovidades(); sistema.abrir(Programa.DIAGNOSTICO) }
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
) { Lista(v.novidades + "Seus arquivos continuam no lugar. O Android vai pedir a sua confirmação.") }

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
        EstadoDaAtualizacao.EmDia -> Text("O X-OS está em dia.", Modifier.testTag("em-dia"), color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodyMedium)
        is EstadoDaAtualizacao.Disponivel -> {
            Text("Versão ${e.versao.nome} disponível, ${formatarBytes(e.versao.tamanho)}", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
            Lista(e.versao.novidades)
            BotaoPC("Baixar e instalar", "baixar-atualizacao", principal = true) { a.baixar(e.versao) }
        }
        is EstadoDaAtualizacao.Baixando -> { Texto("Baixando a versão ${e.versao.nome}…"); LinearProgressIndicator({ e.fracao.coerceIn(0f, 1f) }) }
        is EstadoDaAtualizacao.Pronta -> {
            Texto("A versão ${e.versao.nome} foi baixada e conferida. Se o Android pedir, permita que o X-OS instale aplicativos e toque em Instalar de novo.")
            BotaoPC("Instalar", "instalar-atualizacao", principal = true) { a.instalar(e.arquivo) }
        }
        is EstadoDaAtualizacao.Falhou -> Aviso(e.motivo)
    }
    BotaoPC("Procurar agora", "procurar-atualizacao") { a.procurar() }
    Texto("O X-OS consulta só o repositório do projeto no GitHub e não envia dados seus. Nada é instalado sem a sua confirmação.")
}
