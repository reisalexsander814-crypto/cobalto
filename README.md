# X-OS

Um desktop em tela cheia dentro de um aplicativo Android. Não usa root e não modifica o sistema. O nome do repositório é Cobalto.

**Situação: etapa 2 de 7.** Funcionam o desktop com janelas, terminal, arquivos, editor, monitor, processos, histórico e configurações. Linux, servidores, automações, Gaming Control e System Control ainda não existem. A lista completa está em [docs/arquitetura.md](docs/arquitetura.md).

## Instalar

1. Abra a ramificação `resultados` e baixe `cobalto.apk` no celular.
2. Abra o arquivo e permita a instalação, se o Android pedir.

Requer Android 11 ou superior. Instalar por cima da versão anterior mantém os dados.

## Usar

- **Sair:** botão vermelho, sempre visível. Encerra os terminais e guarda em `Rascunhos` o texto que não foi salvo.
- **Janelas:** arraste pela barra de título e redimensione pelo canto inferior direito. O ícone na barra de tarefas minimiza e traz de volta.
- **Voltar do Android:** minimiza a janela da frente.
- **Terminal:** toque nele para abrir o teclado. `CTRL` vale para a próxima letra.
- **Arquivos:** mostra a mesma pasta do terminal. Use Importar e Exportar para trocar arquivos com o celular.

## Limitações atuais

- Com o X-OS em segundo plano, o Android pode fechar os terminais para liberar memória.
- As janelas não voltam depois que o aplicativo é fechado.
- O terminal só tem os comandos que já vêm no Android.

## Compilar

`./gradlew :app:assembleDebug` (Java 17, Android SDK 36 e NDK).

## Observações

- `app/testes.keystore` é uma chave só de testes. Uma versão pública precisa de outra chave, guardada fora do repositório.
- O terminal usa bibliotecas do Termux. Leia [terceiros/README.md](terceiros/README.md) antes de publicar ou vender.
- Documentos: [auditoria](docs/auditoria.md), [arquitetura e plano](docs/arquitetura.md), [testes](docs/testes.md) e [stack](STACK-INSTALADA.md).
