# X_os.1 e Winlator: avaliação

**Nenhum programa do Windows foi executado até agora.** O que está provado é a comunicação entre o X-OS e o X_os.1.

| Item | X_os.1 | Winlator original |
| --- | --- | --- |
| Base | Winlator Mali 1.2.1, encerrado pelo autor | Projeto original |
| Alvo de vídeo | Chips Mali, como o do Infinix | Geral |
| Aceita que o X-OS escolha o programa | **Sim, provado no emulador** | Não na versão 11.2, [segundo outro projeto](https://github.com/justeozan/orivo/pull/36). Não verificado aqui |
| Exporta atalhos | Sim, em `Winlator/Shortcuts` | Não verificado |
| Licença | MIT, com partes em LGPL e GPL 3 | LGPL 2.1 no arquivo de licença atual (conferido em 31/12/2026), com partes de terceiros |
| Regra do Android | Alvo 28: não pode ir para a Play Store | Não verificado |

**Não há vencedor definido.** O X_os.1 se integra melhor. Qual deles roda melhor no Infinix só o teste abaixo dirá.

## Prova de comunicação

Com os dois aplicativos instalados no emulador, o X-OS leu um atalho exportado e pediu a abertura no ambiente 99, que não existe de propósito. O registro do X_os.1 mostra que ele recebeu o atalho e o número certos, não achou o ambiente e fechou.

O X-OS não sabe se um programa funcionou depois de aberto. Por isso, é você quem marca: funciona, com problemas ou não abre.

## Teste comparativo no Infinix

Use um programa pequeno e gratuito, como o instalador do [7-Zip](https://www.7-zip.org), nos dois aplicativos.

| Verificar | X_os.1 | Winlator |
| --- | --- | --- |
| O ambiente abre | | |
| O programa aparece inteiro | | |
| Aceita toque e teclado | | |
| Tem som, quando deveria | | |
| Acessa a pasta autorizada | | |
| Fecha sem travar | | |
| RAM em uso, pelo Desempenho do X-OS | | |
| Temperatura da bateria antes e depois de 10 minutos | | |
