# Testes

Commit `4cb0707`, 29/12/2026.

## Executados

| Grupo | Resultado |
| --- | --- |
| Unidade: `nucleo` (14), `arquivos` (16) e `janelas` (16, em duas versões) | Aprovados |
| Testes originais do terminal do Termux | Aprovados |
| Análise do código (lint) e verificação de segredos | Aprovadas |
| Interface e integração, emulador Android 14 | 45 de 45 aprovados |
| Atualização da 0.4 para a 0.5 sem perder arquivo | Aprovada |
| Conversa com o Termux 0.118.3 | Aprovada |
| Conversa com o X_os.1 | Aprovada |

Na primeira execução completa, dois testes falharam por demora ao sair. Ver o [relatório](FASE-1-RELATORIO.md).

## No Infinix Hot 60 Pro: tudo pendente

Anote "ok" ou o que aconteceu. Para comprovar, mande a captura da tela.

| Nº | Teste | Como fazer | Resultado |
| --- | --- | --- | --- |
| 1 | Instalação | Instalar por cima da versão atual | |
| 2 | Primeira abertura | Conferir se os arquivos e atalhos continuam lá | |
| 3 | Tela cheia | As barras do Android somem | |
| 4 | Saída | Tocar em Sair 10 vezes; deve fechar em até 2 s | |
| 5 | Reabertura | Abrir de novo e ver o Tempo de abertura no Desempenho | |
| 6 | Ligação | Receber uma ligação e voltar | |
| 7 | Notificação | Receber uma mensagem com o X-OS aberto | |
| 8 | Troca de aplicativo | Ir ao WhatsApp e voltar; as janelas continuam | |
| 9 | Teclado virtual | Digitar no Editor e no Terminal, em pé e deitado | |
| 10 | Teclado físico | Ctrl+Alt+M e Ctrl+Alt+V | |
| 11 | Mouse | Duplo clique e botão direito | |
| 12 | Rotação | Girar com quatro janelas abertas | |
| 13 | Várias janelas | Abrir cinco programas | |
| 14 | Redimensionar | Puxar o canto e encaixar na borda | |
| 15 | Explorador | Criar, copiar, mover e renomear | |
| 16 | Lixeira | Apagar e restaurar | |
| 17 | Downloads | Baixar um PDF | |
| 18 | Terminal | `ls /system` | |
| 19 | Navegador | Três abas e um site com login | |
| 20 | Reprodutor | Uma música e um vídeo | |
| 21 | Memória | Anotar RAM do X-OS e memória virtual | |
| 22 | Bateria | Anotar a carga antes e depois de 30 minutos | |
| 23 | Temperatura | Anotar a da bateria antes e depois de 30 minutos | |
| 24 | Encerramento inesperado | Forçar parada nas configurações do Android e reabrir | |
| 25 | Backup | Fazer, criar um arquivo novo e restaurar | |

## Uso prolongado

1. Modo Equilibrado, carga acima de 80 %, sem carregador.
2. Por 2 horas, alternar entre navegador, editor e terminal.
3. A cada 30 minutos, anotar RAM do X-OS, bateria e temperatura.
4. Repetir no modo Econômico e comparar.
5. Se fechar sozinho, abrir o Histórico e mandar a captura.
