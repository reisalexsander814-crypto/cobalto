# Auditoria inicial

Feita em 28/12/2026 sobre o commit `7be1564`, branch `etapa-1-estrutura`. A `main` só tinha um README.

## O que existia

| Parte | Situação | Evidência |
| --- | --- | --- |
| Tela cheia com barras ao deslizar | Funciona | `MainActivity.ocultarBarras` |
| Sair com um toque | Funciona | Teste repetia 20 vezes no emulador |
| Aparelho: 7 dados com origem | Funciona | `lerAparelho` |
| Terminal, Monitor, Processos | Só visual | Abriam "Ainda não funciona" |
| Compilação e teste automáticos | Funciona | GitHub Actions, emulador com Android 15 |

- **Arquitetura:** um módulo, 4 arquivos Kotlin. A navegação era uma troca de tela por vez, sem janelas.
- **Dependências:** Compose, Material 3, Activity e Core KTX.
- **Permissões, serviços e outros processos:** nenhum.
- **Armazenamento:** nenhum. Nada era lembrado entre aberturas.
- **Testes:** 2, ambos no emulador. Nenhum teste no Infinix.

## O que não existia

Dos 15 módulos pedidos, nenhum estava pronto. A base de tela cheia, a saída e a compilação automática foram mantidas.

## Riscos encontrados

- `app/testes.keystore` está no repositório com senha conhecida. Serve só para testes; a versão pública precisa de outra chave.
- As ações do GitHub usam versões que avisam sobre Node 20 e `setup-java@v4` descontinuados. Ainda funcionam.
