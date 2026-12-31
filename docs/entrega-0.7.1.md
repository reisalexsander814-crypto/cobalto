# Entrega 0.7.1: uma central por recurso

31/12/2026, ramificação `versao-0.7.1`, feita sobre a 0.7.0 (`etapa-1-diagnostico`). A 0.6 e a 0.7.0 continuam intactas.

| Mudança | Arquivos principais |
| --- | --- |
| Bluetooth só em Periféricos. Ajustes rápidos, Configurações e Jogos levam para lá | `PaineisDaBandeja`, `TelaDeConfiguracoes`, `TelaDeJogos`, `TelaDePerifericos` |
| Estado do Bluetooth muda na hora | `BarraDeTarefas` |
| Desempenho e Processos em um programa, com abas. Atalhos e backups antigos levam ao novo lugar | `Programas`, `Modelos`, `Configuracoes` |
| "Explorador" sai da área de trabalho, porque repetia "Este Computador". Fica na barra e no menu. Quem mudou os ícones originais não é afetado | `Sistema`, `Configuracoes` |
| O programa Downloads passa a se chamar Gerenciador de downloads. A pasta mantém o nome | `Modelos` |
| Velocidade da rede e bateria se atualizam em Configurações | `TelaDeConfiguracoes` |
| A cópia periódica da sessão não ocupa mais a linha principal | `Sistema`, `SessaoSalva`, `MainActivity` |
| Consulta de memória baixa uma vez por minuto, porque o Android 14 deixou de avisar o aplicativo que está na tela | `MainActivity` |
| O atualizador recusa um arquivo assinado por outra chave | `Atualizador`, `Assinatura` |

## Testes

Commit `87d69ac`: 57 testes de interface no emulador com Android 14 e 58 de unidade, sem falhas. As integrações com o Termux e o X_os.1 também passaram. A atualização da 0.4 para a 0.7.1 manteve os arquivos.

**Falhas no caminho:** o programa inicial do emulador travou e cobriu a tela, o servidor de bibliotecas recusou um download, e um teste novo não avançava o relógio simulado. Nenhuma era do X-OS. O roteiro agora reprova se o próprio X-OS parar de responder.

## Limitações

- O APK continua assinado com a chave de testes, que é pública. A conferência nova só protege de verdade depois da troca de chave.
- Abrir e salvar textos, de até 200 KB, e a medida antes e depois de um jogo ainda usam a linha principal.
- Nada foi testado em celular real.
- A versão não foi publicada em `atualizacoes`: ninguém a recebe sozinho.
