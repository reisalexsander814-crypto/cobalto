# X-OS

Um desktop em tela cheia dentro de um aplicativo Android. Não usa root e não modifica o sistema. O nome do repositório é Cobalto.

**Situação: versão 0.5, Fase 1 implementada e aprovada no emulador; falta o teste no celular.** O relatório está em [docs/fase-1/FASE-1-RELATORIO.md](docs/fase-1/FASE-1-RELATORIO.md). Funcionam a área de trabalho com ícones, a barra de tarefas, o menu Iniciar, as janelas, o Explorador, o Navegador, o Terminal, o Editor simples, downloads, mídia, visualizador, calculadora, processos, desempenho e configurações com backup. Programas do Windows e Linux pelo Termux são experimentais e dependem de outros aplicativos. Inteligência artificial e automações ainda não existem.

## Instalar

1. Abra a ramificação `resultados-fase-1-fundacao` (0.5) ou `resultados` (0.4) e baixe `cobalto.apk` no celular.
2. Abra o arquivo e permita a instalação, se o Android pedir.

Requer Android 11 ou superior. Instalar por cima da versão anterior mantém os dados.

## Usar

- **Sair:** botão vermelho no canto da barra de tarefas. Encerra os terminais e guarda em `Rascunhos` o texto que não foi salvo.
- **Teclado aberto com o celular deitado:** a janela ocupa todo o espaço e a barra some. Feche o teclado para ela voltar.
- **Janelas:** arraste pela barra de título e redimensione pelo canto. Levar a janela até a borda a encaixa em metade da tela.
- **Celular deitado:** use Tela, nos ajustes rápidos.
- **Arquivos do celular:** exigem a permissão "todos os arquivos", pedida só quando você abre essa área.

## Limitações atuais

- Nada foi testado em um celular real, só no emulador.
- O Terminal só tem os comandos que já vêm no Android.
- O Editor não tem abas, número de linha nem cores de sintaxe.
- Os aplicativos do celular abrem no Android, fora das janelas do X-OS.
- Wi-Fi e Bluetooth abrem o painel do Android.

## Compilar

`./gradlew :app:assembleDebug` (Java 17, Android SDK 36 e NDK).

## Observações

- `app/testes.keystore` é uma chave só de testes. Uma versão pública precisa de outra chave, guardada fora do repositório.
- O terminal usa bibliotecas do Termux. Leia [terceiros/README.md](terceiros/README.md) antes de publicar ou vender.
- Documentos: [auditoria](docs/auditoria.md), [arquitetura e plano](docs/arquitetura.md), [testes](docs/testes.md) e [stack](STACK-INSTALADA.md).
