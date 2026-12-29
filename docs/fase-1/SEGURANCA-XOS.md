# Segurança do X-OS

## Auditoria de credenciais

Foram verificados todos os arquivos e todo o histórico do Git, fora o código de terceiros.

| Item | Resultado |
| --- | --- |
| `app/testes.keystore` | Chave **de testes**, pública, com senha `android`. Nunca foi chave de lançamento |
| Chaves de API, tokens e senhas de contas | Nenhum encontrado |

**Risco real:** quem baixar essa chave pode criar um APK que o Android aceite como atualização do seu. Instale o X-OS só pela ramificação de resultados deste repositório, e não distribua a outras pessoas antes da troca.

A compilação agora falha se uma chave ou um arquivo de assinatura for enviado ao repositório.

## Criar a chave de lançamento

A troca é definitiva: o Android não aceita atualização com outra chave. **Faça um backup no X-OS antes**, porque será preciso desinstalar a versão atual.

1. Em um computador ou no Termux com `openjdk-17`, rode:

   `keytool -genkeypair -keystore lancamento.p12 -storetype PKCS12 -alias xos -keyalg RSA -keysize 4096 -validity 10000`
2. Guarde `lancamento.p12` e a senha em dois lugares seguros. Se perder, não haverá como atualizar o aplicativo.
3. Gere o texto da chave: `base64 -w0 lancamento.p12`
4. No GitHub, em Settings, Secrets and variables, Actions, crie `XOS_CHAVE_BASE64`, `XOS_CHAVE_SENHA` e `XOS_CHAVE_APELIDO` (o apelido é `xos`).
5. Confira em Configurações, Sobre: a assinatura deve aparecer como "De lançamento".

Não envie a senha nem o arquivo por chat ou e-mail.

## Permissões

| Permissão | Para quê |
| --- | --- |
| Internet e estado da rede | Navegador, downloads e situação da conexão |
| Serviço em primeiro plano | Manter terminais e downloads |
| Notificações | Mostrar que há trabalho em segundo plano. Opcional |
| Todos os arquivos | Memória do celular e atalhos do Windows. Opcional |
| Executar comandos no Termux | Só com o Termux instalado. Opcional |
| Pedir desinstalação | Abre a confirmação do próprio Android |

## Limites conhecidos

- O X_os.1 aceita pedidos de qualquer aplicativo do celular, não só do X-OS. Vem assim do código de origem.
- Os sites não recebem câmera, microfone, localização nem funções do X-OS.
- O arquivo de backup **não é criptografado**. Quem tiver o arquivo pode ler o conteúdo.
