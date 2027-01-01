# Versões

| Nome | O que é | Aplicativo | Commit |
| --- | --- | --- | --- |
| 0.4 | Desktop do X-OS | `io.github.reisalexsander814_crypto.cobalto` | `56a0ffe` |
| 0.5 | Fase 1: backup, modos de uso, Windows e Termux experimentais | `io.github.reisalexsander814_crypto.cobalto` | `4cb0707`, ramificação `fase-1-fundacao` |
| 0.6 | Áreas de trabalho, jogos, testes do aparelho e atualização | `io.github.reisalexsander814_crypto.cobalto` | `03d0374`, ramificação `entrega-0.6` |
| 0.7 | Análise do aparelho, periféricos e teste de entrada. Falta validar no Infinix | `io.github.reisalexsander814_crypto.cobalto` | `fe9a528`, ramificação `etapa-1-diagnostico` |
| 0.7.1 | Uma central por recurso, sem repetições. Falta validar no Infinix | `io.github.reisalexsander814_crypto.cobalto` | `87d69ac`, ramificação `versao-0.7.1` |
| 0.8.0 | Visual CORELINE e instalação do motor do Windows pelo X-OS | `io.github.reisalexsander814_crypto.cobalto` | `7ae1e09`, ramificação `versao-0.8.0` |
| 0.8.1 | Atualização de verdade ao abrir, e Análise e testes juntos | `io.github.reisalexsander814_crypto.cobalto` | ramificação `versao-0.8.1` |
| 0.9.0 | Emulador dentro do X-OS, Loja, barra e menu de PC | `io.github.reisalexsander814_crypto.cobalto` | ramificação `versao-0.9.0` |
| 0.9.1 | Sem programas repetidos, Loja com selos, instalação leve e atalhos no navegador | `io.github.reisalexsander814_crypto.cobalto` | ramificação `versao-0.9.1` |
| 0.9.2 | A tela completa do Winlator volta a ser a entrada principal da Emulação | `io.github.reisalexsander814_crypto.cobalto` | ramificação `versao-0.9.2` |
| 0.9.3 | Winlator com telas e funções originais, dentro do X-OS | `io.github.reisalexsander814_crypto.cobalto` | ramificação `versao-0.9.3` |
| 0.9.4 | Emulador instalado e configurado pelo X-OS, sem mandar procurar fora | `io.github.reisalexsander814_crypto.cobalto` | ramificação `versao-0.9.4` |
| Motor 1 (X_os.1) | Motor de programas do Windows, com ícone próprio | `io.xos.pc` | `8a96f78`, arquivos em `motor-1` |
| Motor 2 | O mesmo, sem ícone e com preparo automático | `io.xos.pc` | arquivos em `motor` |
| Motor 3 | Winlator Mali 1.2.1 com as telas originais, sem ícone e com preparo automático | `io.xos.pc` | arquivos em `motor` |
| Motor 4 | O programa fica em tarefa própria e não fecha ao trocar de aplicativo. Barra clássica | `io.xos.pc` | arquivos em `motor` |

**Não apagar as ramificações `motor` e `motor-1`:** os X-OS instalados baixam o motor de lá.

**Se for pedido para apagar o emulador:** no celular, use Remover emulador. No projeto, retire `emulador/`, `emulador-pc.yml`, `testar-pc.sh`, `Emulacao`, `InstaladorDoMotor` e a parte dele na Loja.
