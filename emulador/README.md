# Motor do X-OS

Motor de programas do Windows para o X-OS. É um pacote separado (`io.xos.pc`), sem ícone e aberto só pelo X-OS, porque o motor precisa de uma regra antiga do Android (alvo 28) que o X-OS não usa.

**Situação: protótipo.** Nada foi testado em celular real. Testes e barreiras: [auditoria](../docs/auditoria-windows.md).

- Origem: [Winlator Mali 1.2.1](https://github.com/GunaCharanTeja/WinlatorMali), na versão exata de `base.txt`. A compilação baixa o código e aplica `adaptar.py`.
- Mudanças: identificador, ícone escondido, volta para o X-OS ao sair, preparo automático e ajuste inicial por chip e memória. As telas, os textos e as funções são os do original, em inglês, incluindo as configurações da comunidade, que usam um servidor do autor do Winlator Mali.
- Fontes grandes em chinês e japonês retiradas do ambiente inicial: ocupavam 68 MB e algumas são proprietárias. Jogos nesses idiomas podem mostrar quadrados no lugar do texto.
- `java/` tem o preparo automático: sistema de base, Proton 10 e um ambiente ajustado ao aparelho. O endereço e o resumo do Proton são fixados na compilação.
- `remendo.py` faz a atualização pequena entre duas versões do motor.
- Não traz jogos nem o Windows.

## Licenças

O código principal é MIT. Há partes em LGPL (Wine, vkd3d) e GPL 3 (libadrenotools). Ao distribuir para o público, é obrigatório manter os créditos e oferecer o código-fonte correspondente, incluindo os arquivos desta pasta.

Antes de publicar, ainda é preciso revisar as fontes ocidentais (Arial, Times e outras) e as bibliotecas DirectX da Microsoft que vêm no pacote de origem.

## Conferido no código de origem

- Conexões: GitHub, Steam (capas), SteamGridDB, PCGamingWiki e um servidor particular do autor, desligado aqui.
- A busca não achou carregamento de código Java pela internet nem bibliotecas de rastreamento.
- Há arquivos já compilados, como o sistema de base e os drivers. Eles não foram conferidos por dentro.
