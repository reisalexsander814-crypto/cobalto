# Entrega 0.7: diagnóstico e periféricos

Commit `fe9a528`, 30/12/2026, ramificação `etapa-1-diagnostico`. Etapa 1 do plano dos 12 módulos.

| Mudança | Arquivos principais | Estado |
| --- | --- | --- |
| Análise do aparelho na primeira abertura e quando a pessoa pedir | `Diagnostico`, `TelaDeDiagnostico` | Testada no emulador |
| GPU, OpenGL ES, Vulkan, tela, recursos e sensores | `LeitorDaGpu`, `MonitorDeHardware` | Testada no emulador, que não tem GPU real |
| Notas de capacidade para 8 usos e modo recomendado | `Capacidade` | Regras testadas. São estimativas, por tabela |
| Lista de periféricos, USB e histórico | `Perifericos`, `Periferico` | Implementada. **Não testada com aparelho real** |
| Teste de teclas, mouse, analógicos e gatilhos | `Perifericos`, `MainActivity` | Teclas e mouse testados com eventos montados. Analógicos e gatilhos sem teste |
| Cinco itens novos no roteiro, agora com 18 | `Testes` | Falta o uso no Infinix |

**Testes:** 54 no emulador com Android 14 e 57 de unidade, sem falhas. A atualização da 0.4 para a 0.7 manteve os arquivos.

**Falha no caminho:** na primeira execução, o roteiro não achou um botão da versão 0.4 em 5 tentativas. A espera aumentou e passou a guardar uma foto.

**Limitações**

- O Android não diz se um teclado ou controle está por Bluetooth. O X-OS só afirma USB quando o mesmo modelo aparece na lista USB.
- Bateria e vibração do controle só no Android 12 ou superior, se o modelo informar.
- O teste de teclas vale dentro do X-OS. Sem root, ele não envia teclas a outros aplicativos.
- O APK continua assinado com a chave de testes, que é pública.

**Pendente para concluir a etapa:** relatório do Infinix com um teclado, um mouse e um controle reais. A versão ainda não foi publicada em `atualizacoes`.
