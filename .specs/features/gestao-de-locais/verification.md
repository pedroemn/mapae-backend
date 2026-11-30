# Gestão administrativa de locais verification

**Verdict**: FAIL
**Proofs**: `proofs.md` at 43a492c
**Verifier**: independent sub-agent (author != verifier)

## Checks

| Check | Test | Holds |
| --- | --- | --- |
| C1 | `./mvnw -q compile` (dependência `software.amazon.awssdk:s3` no `pom.xml`) | yes |
| C2 | `ArmazenamentoSemR2Tests` `aplicacaoSobeSemR2EAFotoSaiSoComAChave` | yes - confere que o bean não é `R2Service` e que a URL é a própria chave |
| C3 | `ArmazenamentoComR2Tests` `clienteEPresignerUsamOEndpointDaConta`, `urlPublicaUsaOEnderecoDaCdn` | yes - o host do cliente e das duas URLs pré-assinadas é o endpoint da conta; a URL pública usa a CDN |
| C4 | `AdministradorSchemaTests` (6 testes) | yes - colunas exatas, CHECK `ADMIN`, únicos `lower()` de username e email, RLS sem políticas |
| C5 | `AdminInicialTests` `criaOAdminNaSubidaAtivoEComPrimeiroAcessoPendente` | yes |
| C6 | `AdminInicialTests` `naoDuplica*`, `AdminInicialSemVariaveisTests` | yes - compara a linha inteira antes e depois; cobre variáveis vazias e só uma das duas |
| C7 | `LoginAdminTests` `loginValidoPorUsernameOuEmailDevolveTokenDeAdmin` | yes - username e email, com maiúsculas; decodifica o JWT e confere `perfil = ADMIN` |
| C8 | `LoginAdminTests` `loginOuSenhaErradosDaoOMesmo401`, `contaNaoAtivaComSenhaCertaDa403SemToken` | yes - corpos dos dois 401 iguais; 403 para INATIVO e BLOQUEADO |
| C9 | `ContaAdminTests` (4 testes) | yes |
| C10 | `SegurancaAdminTests` `semToken*` | yes - sem token, malformado, expirado e outro segredo; Problem Details e a rota não executa. Ver o finding da matriz |
| C11 | `SegurancaAdminTests` `tokenDeUsuarioOuLojaDa403` | yes - USUARIO e LOJA, Problem Details, contador de chamadas em 0 |
| C12 | `SegurancaAdminTests` `tokenDeAdminEhAtendido` | yes |
| C13 | `GestaoLocaisSchemaTests` `categoriasDaMigracaoSaoAsOnzeDaSpec`, `categoriasTemSlugUnicoERls` | yes - as 11 slugs exatas, colunas, único do slug e RLS |
| C14 | `CategoriasTests` (5 testes) | yes - a ordem esperada difere da ordem de inserção, então um `ORDER BY` ausente falharia |
| C15 | `AdminLocaisCadastroTests` `cadastroValido*` | yes - `Location`, `situacao`, `criado_por`/`atualizado_por`, datas e colunas de login nulas no banco |
| C16 | `AdminLocaisCadastroTests` `campoObrigatorio*`, `campoForaDaRegra*` | yes nos casos que nomeia; não cobre nome aparado com menos de 2 caracteres (finding) |
| C17 | `AdminLocaisCadastroTests` `soComObrigatoriosDa201` | yes |
| C18 | `AdminLocaisCadastroTests` `categoriaInexistenteDa400EmCategoriaId` | yes |
| C19 | `AdminLocaisCadastroTests` `horarioInvalidoOuSobrepostoDa400EmHorarios`, `horarioQueSoEncostaNoOutroEhAceito` | yes - dia, formato, igualdade, sobreposição, virada do dia e de domingo para segunda, e o lado aceito do limite |
| C20 | `AdminLocaisCadastroTests` `fotoAcimaDeDezDa400EmFotos`, `fotoInvalidaDa400EmFotos`, `fotoAteDezEhAceitaNaOrdemEnviada` | yes - 11 recusa, 10 aceita, na ordem |
| C21 | `AdminLocaisCadastroTests` `evento*`, `periodoForaDeEventoDa400NoCampo` | yes - `fim` igual, anterior e igual em outro fuso |
| C22 | `AdminLocaisCadastroTests` `nomeRepetidoEhAceito` | yes |
| C23 | `AdminLocaisCadastroTests` `camposDoServidorNoCorpoSaoIgnorados` | yes |
| C24 | `AdminLocaisConsultaTests` `listaTrazAtivosDesativadosEventosEncerradosELojasPorNome`, `listaSemLocaisVemVazia` | yes - a ordem por nome difere da ordem de id |
| C25 | `AdminLocaisConsultaTests` `filtr*` | yes - situação, categoria, nome sem maiúsculas e acentos, curingas como texto, combinados |
| C26 | `AdminLocaisConsultaTests` `paginacao*` | yes nos limites da spec; página alta dá 500 (finding) |
| C27 | `AdminLocaisConsultaTests` `detalhe*` | yes |
| C28 | `AdminLocaisEdicaoTests` `edicaoValida*` | yes - outro admin em `atualizadoPor`, `criadoPor`/`criadoEm` mantidos, `local_atualizado_em` sai de 2020 |
| C29 | `AdminLocaisEdicaoTests` `edicaoInvalida*` | yes - retrato do local, horários e fotos igual antes e depois |
| C30 | `AdminLocaisEdicaoTests` `edicaoDeIdInexistenteDa404` | yes |
| C31 | `AdminLocaisEdicaoTests` `editarDesativadoMantemODesativado` | yes |
| C32 | `AdminLocaisEdicaoTests` `editarLojaNaoMexeNoLoginDela` | yes - colunas de login iguais e o login da loja funciona depois |
| C33 | `AdminLocaisDesativacaoTests` `desativar*` | yes - repetir por outro admin não muda quem nem quando |
| C34 | `AdminLocaisDesativacaoTests` `reativar*` | yes |
| C35 | `AdminLocaisDesativacaoTests` `naoApagaOLocalOsHorariosNemAsFotos` | yes |
| C36 | `AdminLocaisDesativacaoTests` `lojaDesativadaContinuaLogando` | yes |
| C37 | `AdminLocaisDesativacaoTests` `idInexistenteDa404` | yes |
| C38 | `DescobertaTests` `foraDoMapaFicamDesativadoEEventoEncerrado` | yes - as 4 consultas do mapa, com `containsInAnyOrder` exato |
| C39 | `DescobertaTests` `eventoFuturoApareceNoMapaDesdeOCadastro` | yes |
| C40 | `DisponibilidadeDeLocalTests` (9 testes) | yes - inexistente, desativado, encerrado, recém-encerrado, futuro, em andamento, loja sem posição |
| C41 | `GestaoLocaisSchemaTests` `linhasAntigasDoLocalContinuamIguaisEAtivas` | yes - migra até V20261129120000, grava local do V2 e loja, migra o resto e compara |

## Findings

| Finding | Evidence | Fix | Closed |
| --- | --- | --- | --- |
| GLOC-13: um nome com 1 caractere útil é aceito quando vem com espaço (`" A"` dá 201 e grava `"A"`) | `AdminLocaisController.java:114`: `@Size(min = 2, max = 200)` vale para o texto cru; `GestaoDeLocais.java:134` grava `informado.nome().trim()`. Exemplo próprio (teste descartável `nome = " A"`): `Status expected:<400> but was:<201>` | validar o tamanho do nome depois do `trim` (no serviço, em `campos.nome`) e acrescentar `" A"` ao `foraDaRegra` de `AdminLocaisCadastroTests` | working tree sobre 43a492c, sem commit (AD-001): `GestaoDeLocais.validar` confere o mínimo depois do trim; `" A"` e `"  A  "` no `foraDaRegra`. Prova C16 (43 testes) verde na rodada 2 |
| GLOC-23: uma `pagina` alta, que a spec aceita (`pagina >= 0`), dá 500 em vez de página vazia ou 400 | `GestaoDeLocais.java:92`: `PageRequest.of(pagina, tamanho, ...)` sem limite; `AdminLocaisController.java:75` só tem `@Min(0)`. Exemplo próprio: `pagina=30000000&tamanho=100` e `pagina=2147483647&tamanho=100` lançam `InvalidDataAccessApiUsageException: Page offset exceeds Integer.MAX_VALUE`, que nenhum tratador converte | limitar `pagina` para que `pagina * tamanho` caiba em `int` (400) ou devolver página vazia, e testar em `paginacaoForaDosLimitesDa400` com `pagina=30000000&tamanho=100` | working tree sobre 43a492c, sem commit (AD-001): página além do alcance do int volta vazia com os totais (`GestaoDeLocais.listar`); teste `paginacaoDepoisDoFimDevolvePaginaVaziaComOsTotais` (3, 30000000, 2147483647). Prova C26 (8 testes) verde na rodada 2 |
| A matriz pede "401, 403 e 200 em cada rota de `/admin/**`", e os testes de C10 a C12 usam só uma rota sintética; `GET /admin/locais` e `GET /admin/locais/{id}` não têm teste de 401 nem de 403, e o 401 nas rotas reais só existe no `POST` | `SegurancaAdminTests.java:54` (`ROTA = "/api/v1/admin/teste"`); nas rotas reais, `isUnauthorized` só em `AdminLocaisCadastroTests.java:411` e `isForbidden` só em POST, PUT e nas duas de desativação. O design (Riscos) diz que o teste do T2 percorre todas as rotas | parametrizar `SegurancaAdminTests` (ou um teste novo) pelas 6 rotas reais, com sem token (401) e USUARIO/LOJA (403) | working tree sobre 43a492c, sem commit (AD-001): `SegurancaAdminTests` percorre as 6 rotas reais (401 sem token e malformado, 403 USUARIO e LOJA, status do controller com ADMIN). Provas C10 (10), C11 (9) e C12 (7) verdes na rodada 2 |

## Rodada 2

**Proofs**: `proofs.md` rodado de novo sobre 43a492c + as correções no working tree: as 41 provas e `./mvnw -q verify` com exit 0. Os testes novos foram conferidos contra o código antigo (com a correção guardada em `git stash`): os 2 casos de nome aparado e as 2 páginas enormes falharam, e passam com a correção.
