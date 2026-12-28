# X_os.1 (X-OS PC)

Motor de programas do Windows para o X-OS. É um segundo aplicativo (`io.xos.pc`), porque o motor precisa de uma regra antiga do Android (alvo 28) que o X-OS não usa.

**Situação: protótipo.** Nada foi testado em celular real. Testes e barreiras: [auditoria](../docs/auditoria-windows.md).

- Origem: [Winlator Mali 1.2.1](https://github.com/GunaCharanTeja/WinlatorMali), na versão exata de `base.txt`. A compilação baixa o código e aplica `adaptar.py`.
- Mudanças: nome, ícone, primeiras telas em português, ajuste inicial por chip e memória, e servidor de configurações da comunidade desligado.
- O Proton é baixado pelo usuário, de repositórios do GitHub, na primeira abertura.
- Não traz jogos nem o Windows.

## Licenças

O código principal é MIT. Há partes em LGPL (Wine, vkd3d) e GPL 3 (libadrenotools). Ao distribuir para o público, é obrigatório manter os créditos e oferecer o código-fonte correspondente, incluindo os arquivos desta pasta.

## Conferido no código de origem

- Conexões: GitHub, Steam (capas), SteamGridDB, PCGamingWiki e um servidor particular do autor, desligado aqui.
- A busca não achou carregamento de código Java pela internet nem bibliotecas de rastreamento.
- Há arquivos já compilados, como o sistema de base e os drivers. Eles não foram conferidos por dentro.
