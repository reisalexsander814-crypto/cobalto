# Arquitetura do X-OS

| Camada | Módulos | Depende do Android |
| --- | --- | --- |
| Núcleo | `nucleo`, `janelas`, `arquivos` | Não |
| Desktop | `app` (telas, barra, menu, programas) | Sim, por enquanto |
| Plataforma | `monitor`, `terminal` e as classes de `app` listadas abaixo | Sim |
| Integrações | `Termux`, `ProgramasDoWindows` | Sim, atrás do contrato `AmbienteExterno` |

## Divisão da classe `Sistema`

| Responsabilidade | Onde está agora |
| --- | --- |
| Terminais e abas | `Terminais` |
| Avisos do X-OS | `CentralDeAvisos` |
| Aplicativos do celular, abrir e compartilhar | `AplicativosDoAndroid` |
| Sessão guardada em disco | `SessaoSalva` |
| Backup | `Backup`, `Preferencias` e `CopiaDeSeguranca` |
| Windows e Linux | `ProgramasDoWindows` e `Termux` |
| Tipos do desktop | `Modelos` |
| **Ainda em `Sistema`** | Janelas, páginas do navegador, documentos, mídia e recuperação de sessão |

`Sistema` virou a porta de entrada: as telas continuam falando com ele, e ele repassa o trabalho. Próximos passos, um por vez e com os testes aprovados entre eles: páginas do navegador, documentos, mídia e, por último, a recuperação de sessão.

## Contratos

- `AmbienteExterno`: nome e situação (não instalado, falta permissão, pronto).
- `AmbienteDeComandos`: recebe um `Comando` e devolve saída, erro, código ou o motivo de não ter rodado.
- `Leitura`: um valor com a origem ou uma ausência com o motivo.

O núcleo conhece só os contratos. Um adaptador para Windows ou Linux implementará os mesmos.

## Regras mantidas

- Nada falso no menu. O que é experimental diz isso na própria tela.
- Falha isolada: erro de arquivo, comando ou motor vira mensagem, não encerra o X-OS.
- Nenhum serviço permanente. As leituras só rodam com a janela aberta.
