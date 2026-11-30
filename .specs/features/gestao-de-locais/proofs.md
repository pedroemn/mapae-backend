# Gestão administrativa de locais proofs

**HEAD**: 43a492c + working tree sem commit (AD-001)
**Rodado em**: 2026-11-30T02:01:08Z, à mão (sem Python; ver tasks.md)
**Observação**: cada comando roda como está em tasks.md, sem o `-q`, para a saída mostrar quantos testes o filtro selecionou.

| Check | Comando | Saída | Testes |
| --- | --- | --- | --- |
| C1 | `./mvnw -q compile` | 0 | BUILD SUCCESS |
| C2 | `./mvnw -q test -Dtest='ArmazenamentoSemR2Tests'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C3 | `./mvnw -q test -Dtest='ArmazenamentoComR2Tests'` | 0 | Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 |
| C4 | `./mvnw -q test -Dtest='AdministradorSchemaTests'` | 0 | Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 |
| C5 | `./mvnw -q test -Dtest='AdminInicialTests#criaOAdminNaSubida*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C6 | `./mvnw -q test -Dtest='AdminInicialTests#naoDuplica*,AdminInicialSemVariaveisTests'` | 0 | Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 |
| C7 | `./mvnw -q test -Dtest='LoginAdminTests#loginValido*'` | 0 | Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 |
| C8 | `./mvnw -q test -Dtest='LoginAdminTests#login*Errad*,LoginAdminTests#contaNaoAtiva*'` | 0 | Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 |
| C9 | `./mvnw -q test -Dtest='ContaAdminTests'` | 0 | Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 |
| C10 | `./mvnw -q test -Dtest='SegurancaAdminTests#semToken*'` | 0 | Tests run: 10, Failures: 0, Errors: 0, Skipped: 0 |
| C11 | `./mvnw -q test -Dtest='SegurancaAdminTests#tokenDe*Da403'` | 0 | Tests run: 9, Failures: 0, Errors: 0, Skipped: 0 |
| C12 | `./mvnw -q test -Dtest='SegurancaAdminTests#tokenDeAdmin*'` | 0 | Tests run: 7, Failures: 0, Errors: 0, Skipped: 0 |
| C13 | `./mvnw -q test -Dtest='GestaoLocaisSchemaTests#categorias*'` | 0 | Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 |
| C14 | `./mvnw -q test -Dtest='CategoriasTests'` | 0 | Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 |
| C15 | `./mvnw -q test -Dtest='AdminLocaisCadastroTests#cadastroValido*'` | 0 | Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 |
| C16 | `./mvnw -q test -Dtest='AdminLocaisCadastroTests#campoObrigatorio*,AdminLocaisCadastroTests#campoForaDaRegra*'` | 0 | Tests run: 43, Failures: 0, Errors: 0, Skipped: 0 |
| C17 | `./mvnw -q test -Dtest='AdminLocaisCadastroTests#soComObrigatorios*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C18 | `./mvnw -q test -Dtest='AdminLocaisCadastroTests#categoriaInexistente*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C19 | `./mvnw -q test -Dtest='AdminLocaisCadastroTests#horario*'` | 0 | Tests run: 15, Failures: 0, Errors: 0, Skipped: 0 |
| C20 | `./mvnw -q test -Dtest='AdminLocaisCadastroTests#foto*'` | 0 | Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 |
| C21 | `./mvnw -q test -Dtest='AdminLocaisCadastroTests#evento*,AdminLocaisCadastroTests#periodoForaDeEvento*'` | 0 | Tests run: 9, Failures: 0, Errors: 0, Skipped: 0 |
| C22 | `./mvnw -q test -Dtest='AdminLocaisCadastroTests#nomeRepetido*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C23 | `./mvnw -q test -Dtest='AdminLocaisCadastroTests#camposDoServidor*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C24 | `./mvnw -q test -Dtest='AdminLocaisConsultaTests#lista*'` | 0 | Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 |
| C25 | `./mvnw -q test -Dtest='AdminLocaisConsultaTests#filtr*'` | 0 | Tests run: 13, Failures: 0, Errors: 0, Skipped: 0 |
| C26 | `./mvnw -q test -Dtest='AdminLocaisConsultaTests#paginacao*'` | 0 | Tests run: 8, Failures: 0, Errors: 0, Skipped: 0 |
| C27 | `./mvnw -q test -Dtest='AdminLocaisConsultaTests#detalhe*'` | 0 | Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 |
| C28 | `./mvnw -q test -Dtest='AdminLocaisEdicaoTests#edicaoValida*'` | 0 | Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 |
| C29 | `./mvnw -q test -Dtest='AdminLocaisEdicaoTests#edicaoInvalida*'` | 0 | Tests run: 8, Failures: 0, Errors: 0, Skipped: 0 |
| C30 | `./mvnw -q test -Dtest='AdminLocaisEdicaoTests#edicaoDeIdInexistente*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C31 | `./mvnw -q test -Dtest='AdminLocaisEdicaoTests#editarDesativado*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C32 | `./mvnw -q test -Dtest='AdminLocaisEdicaoTests#editarLoja*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C33 | `./mvnw -q test -Dtest='AdminLocaisDesativacaoTests#desativar*'` | 0 | Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 |
| C34 | `./mvnw -q test -Dtest='AdminLocaisDesativacaoTests#reativar*'` | 0 | Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 |
| C35 | `./mvnw -q test -Dtest='AdminLocaisDesativacaoTests#naoApaga*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C36 | `./mvnw -q test -Dtest='AdminLocaisDesativacaoTests#lojaDesativada*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C37 | `./mvnw -q test -Dtest='AdminLocaisDesativacaoTests#idInexistente*'` | 0 | Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 |
| C38 | `./mvnw -q test -Dtest='DescobertaTests#foraDoMapa*'` | 0 | Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 |
| C39 | `./mvnw -q test -Dtest='DescobertaTests#eventoFuturo*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |
| C40 | `./mvnw -q test -Dtest='DisponibilidadeDeLocalTests'` | 0 | Tests run: 9, Failures: 0, Errors: 0, Skipped: 0 |
| C41 | `./mvnw -q test -Dtest='GestaoLocaisSchemaTests#linhasAntigas*'` | 0 | Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 |

## Build

| Comando | Saída |
| --- | --- |
| `./mvnw -q verify` | 0 |
