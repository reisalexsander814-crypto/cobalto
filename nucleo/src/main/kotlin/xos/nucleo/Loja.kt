package xos.nucleo

/** O que um item da Loja pede do aparelho. */
enum class Exigencia { LIVRE, JOGO_DE_CELULAR, FORTNITE, EMULADOR, STEAM_NO_CELULAR, TRANSMISSAO, WINDOWS_DE_VERDADE }

/** Na ordem em que a Loja mostra. */
enum class Selo(val titulo: String) { COMPATIVEL("Compatível"), LIMITADO("Limitado"), TRANSMISSAO("Só por transmissão"), NAO_RODA("Não roda neste celular") }

/** Selo e, quando não é o melhor, o motivo. São estimativas por regras fixas: só instalar e abrir confirma. */
fun selar(e: Exigencia, f: FichaDoAparelho, arm64: Boolean): Pair<Selo, String?> {
    val gb = 1024L * 1024 * 1024
    return when (e) {
        Exigencia.LIVRE -> Selo.COMPATIVEL to null
        Exigencia.JOGO_DE_CELULAR -> if (f.ramTotal < 2.6 * gb) Selo.LIMITADO to "Pouca memória para jogos" else Selo.COMPATIVEL to null
        Exigencia.FORTNITE -> when {
            !f.bits64 || f.ramTotal < 3.5 * gb -> Selo.NAO_RODA to "A Epic pede 4 GB de memória e 64 bits"
            else -> when (gpuServeAoFortnite(f.gpu)) {
                true -> Selo.COMPATIVEL to null
                false -> Selo.NAO_RODA to "A placa de vídeo fica abaixo do mínimo da Epic"
                null -> Selo.LIMITADO to "Placa de vídeo fora da lista do X-OS. Confira na página da Epic"
            }
        }
        Exigencia.EMULADOR -> when {
            !arm64 || f.vulkan == null -> Selo.NAO_RODA to "O emulador precisa de processador ARM de 64 bits e Vulkan"
            f.ramTotal < 3.5 * gb -> Selo.LIMITADO to "Pouca memória para o emulador"
            else -> Selo.LIMITADO to "Pelo emulador do X-OS, ainda experimental"
        }
        Exigencia.STEAM_NO_CELULAR -> if (!arm64 || f.vulkan == null) Selo.NAO_RODA to "Precisa de processador ARM de 64 bits e Vulkan" else Selo.LIMITADO to "Depende de cada jogo"
        Exigencia.TRANSMISSAO -> Selo.TRANSMISSAO to "Jogue em um computador e veja a imagem aqui"
        Exigencia.WINDOWS_DE_VERDADE -> Selo.NAO_RODA to "O antitrapaça só funciona no Windows de verdade"
    }
}

/** Mínimo publicado pela Epic: Adreno 530, Mali-G71 MP20 ou Mali-G72 MP12. Nulo quando não dá para saber. */
private fun gpuServeAoFortnite(nome: String?): Boolean? {
    val n = nome?.uppercase() ?: return null
    if ("ADRENO" in n) return Regex("""(\d{3})""").find(n)?.value?.toInt()?.let { it >= 530 }
    val nucleos = Regex("""M[PC](\d+)""").find(n)?.groupValues?.get(1)?.toInt()
    if ("MALI-G71" in n) return nucleos?.let { it >= 20 }
    if ("MALI-G72" in n) return nucleos?.let { it >= 12 }
    return faixaDaGpu(nome)?.let { it != FaixaDaGpu.SIMPLES }
}
