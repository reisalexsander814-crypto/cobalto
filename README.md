# Cobalto

Ambiente de computação em tela cheia dentro de um aplicativo Android, sem root e sem modificar o sistema. Nome interno do projeto: X-OS.

**Situação: etapa 1 de 4 da prova de conceito.** Existem a tela cheia, a navegação, o botão de saída e a leitura dos dados do aparelho. Terminal, monitor e processos ainda não funcionam.

## Instalar para testar

1. Na aba **Actions**, abra a última execução aprovada de "Compilar e testar".
2. Baixe `cobalto-apk`, extraia o arquivo e abra o APK no celular.

Requer Android 11 ou superior.

## Compilar

`./gradlew :app:assembleDebug` (Java 17 e Android SDK 36).

## Observações

- `app/testes.keystore` é uma chave só de testes, para atualizar sem desinstalar. Uma versão pública precisa de outra chave, guardada fora do repositório.
- O aplicativo não pede nenhuma permissão nesta etapa.
- Resultados no aparelho real: [docs/testes.md](docs/testes.md).
