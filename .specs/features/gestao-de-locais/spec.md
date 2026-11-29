# Gestão administrativa de locais (BACK-012) Specification

**Status**: Approved
**Approved**: 2026-11-29 - user: "Sim." (resposta à Q26, "Mesmo entendimento?", depois da correção da AD-042)

## Problem Statement

Hoje um local só entra no mapa pelo autocadastro da loja (`POST /api/v1/lojas`), que chega sem posição, sem descrição, sem categoria e sem endereço. Não existe perfil administrador, então ninguém consegue garantir que os dados do mapa são confiáveis. A BACK-012 cria o perfil ADMIN e o serviço com que a equipe administrativa cadastra, consulta, edita, desativa e reativa locais completos, inclusive eventos com período. O painel que vai consumir essa API é outra entrega.

**História:** Como administrador, quero cadastrar e atualizar locais para alimentar o mapa com informações confiáveis.

## Goals

- [ ] Só uma conta ADMIN autenticada opera as rotas de gestão de locais (AD-040, AD-041, AD-042).
- [ ] O admin cadastra, consulta, edita, desativa e reativa locais com todos os campos validados (AD-045, AD-046).
- [ ] Local desativado e evento encerrado saem da descoberta e das novas interações, sem apagar nada (AD-043, AD-047, AD-048, AD-049).
- [ ] Permissões e alterações inválidas têm testes.

## Out of Scope

| Feature | Reason |
| ------- | ------ |
| Telas, navegação, componentes visuais e o painel administrativo | Fora do escopo da BACK-012 |
| Captura de permissões do aparelho | Fora do escopo da BACK-012 |
| Autocadastro por estabelecimentos ou pela comunidade | Limite do produto. O `POST /lojas` que já existe não muda aqui (AD-042) |
| Painel comercial | Limite do produto |
| Gerômetro | Limite do produto |
| Login de loja para o local cadastrado pelo admin | O local do admin é um ponto do mapa sem login (AD-042) |
| CRUD de categorias | A lista vem da migração; mudar é outra migração (AD-044) |
| Entidade `Evento` própria (vários eventos em um local) | Produto completo (AD-047) |
| Gerar URL de upload de fotos | Task própria; aqui só a chave do R2 é guardada (AD-046) |
| Tabela de auditoria com antes e depois de cada alteração | Exagero para o MVP (AD-049) |
| Cadastro público de admin e gestão de vários admins | A primeira conta nasce na subida (AD-040) |
| Feed e confirmação de ida chamarem `DisponibilidadeDeLocal` | Os módulos ainda estão vazios; quem os implementar chama a interface (AD-048) |

---

## Assumptions & Open Questions

| Assumption / decision | Chosen default | Rationale | Confirmed? |
| --------------------- | -------------- | --------- | ---------- |
| Como o admin existe | Tabela `administrador`, `TipoPerfil.ADMIN`, módulo `administracao` | Mesmo padrão de usuário e loja | y |
| Primeira conta de admin | Criada na subida se `MAPAE_ADMIN_EMAIL` e `MAPAE_ADMIN_SENHA` existirem e ainda não houver admin | Nada sensível no git (AD-010) | y |
| Login do admin | `POST /api/v1/auth/admins/login`, username `admin` ou o email | Reaproveita `DadosDeAcesso` e `Autenticador` | y |
| Local cadastrado pelo admin | Sem login de loja; o admin precisa estar autenticado | Escolha do usuário (alternativa A) | y |
| `POST /lojas` | Não muda nesta task | Já entregue e testado | y |
| Desativação | `situacao` própria do local, separada do status da conta; pode reativar | Desativar não bloqueia o login da loja | y |
| Categoria | Tabela `categoria` com 11 categorias da migração, incluindo `evento` | Filtro do RF02 e evento pedido pelo usuário | y |
| Evento | Categoria com `inicio` e `fim` obrigatórios; aparece desde o cadastro e sai do mapa depois do `fim` | Escolha do usuário | y |
| Obrigatoriedade | Na API e no serviço; colunas novas anuláveis no banco | Os locais já gravados no Supabase não têm esses dados | y |
| Coordenadas | Qualquer ponto válido do planeta | Expansão para outras cidades (AD-028) | y |
| Nome repetido | Permitido | Redes com várias unidades | y |
| Edição | `PUT` completo, permitido também em local desativado | Uma só validação | y |
| Paginação do admin | `pagina` a partir de 0, `tamanho` padrão 20 e máximo 100, ordem por `nome` | Tela de administração; a AD-028 vale para o mapa | y |
| Histórico | Nada é apagado; `criado_por`, `atualizado_por`, `desativado_por` e datas | Sem tabela de auditoria no MVP | y |
| R2 | Corrigido na T0; sem configuração, a API devolve só a chave da foto | Os testes precisam rodar sem as chaves | y |
| Commits | O agente não faz commit; o usuário revisa e commita | AD-001 | y |

**Open questions:** nenhuma. Todas foram resolvidas na sessão de 2026-11-29.

---

## User Stories

### P1: Conta de administrador ⭐ MVP

**User Story**: Como equipe administrativa, quero uma conta ADMIN com login, para que só nós cadastremos e alteremos locais.

**Why P1**: Sem ela não há como restringir as operações a administradores.

**Acceptance Criteria**:

1. WHEN as migrações rodam THEN the system SHALL criar a tabela `administrador` com as colunas de `DadosDeAcesso`, `tipo_perfil = 'ADMIN'`, índices únicos de username e email sem diferenciar maiúsculas, e RLS ligado <!-- GLOC-01 -->
2. WHEN a aplicação sobe com `MAPAE_ADMIN_EMAIL` e `MAPAE_ADMIN_SENHA` e não existe admin THEN the system SHALL criar o admin com username `admin`, status `ATIVO` e `primeiro_acesso = true` <!-- GLOC-02 -->
3. WHEN a aplicação sobe e já existe admin, ou as variáveis não existem THEN the system SHALL subir normalmente sem criar nem alterar nenhum admin <!-- GLOC-03 -->
4. WHEN o admin faz `POST /api/v1/auth/admins/login` com login (username ou email) e senha corretos THEN the system SHALL devolver 200 com o JWT, com `perfil = ADMIN` <!-- GLOC-04 -->
5. WHEN o login do admin é inexistente ou a senha está errada THEN the system SHALL responder 401 igual nos dois casos; IF a conta não está `ATIVO` THEN 403 (AD-035) <!-- GLOC-05 -->
6. WHEN o admin chama `GET /api/v1/contas/eu`, a conclusão do primeiro acesso ou a troca de senha THEN the system SHALL atender pelo `ProvedorDeConta` do módulo `administracao` <!-- GLOC-06 -->

**Independent Test**: Subir com as variáveis, logar como admin e chamar `/contas/eu`.

---

### P1: Rotas restritas a administradores ⭐ MVP

**User Story**: Como equipe, quero que só o admin acesse a gestão de locais, para que usuário e loja não alterem o mapa.

**Acceptance Criteria**:

1. WHEN uma rota de `/api/v1/admin/**` é chamada sem token, ou com token inválido ou expirado THEN the system SHALL responder 401 em Problem Details <!-- GLOC-07 -->
2. WHEN uma rota de `/api/v1/admin/**` é chamada com token de USUARIO ou LOJA THEN the system SHALL responder 403 em Problem Details, sem alterar nada <!-- GLOC-08 -->
3. WHEN uma rota de `/api/v1/admin/**` é chamada com token de ADMIN THEN the system SHALL atender a requisição <!-- GLOC-09 -->

---

### P1: Categorias ⭐ MVP

**Acceptance Criteria**:

1. WHEN as migrações rodam THEN the system SHALL criar a tabela `categoria` (`id`, `slug` único, `nome`, `icone`) com: `restaurante`, `bar`, `cafe`, `praia`, `ponto-turistico`, `casa-de-show`, `parque`, `shopping`, `cultura`, `evento`, `outro` <!-- GLOC-10 -->
2. WHEN alguém chama `GET /api/v1/categorias`, com ou sem token THEN the system SHALL devolver 200 com as categorias ordenadas por `nome` <!-- GLOC-11 -->

---

### P1: Cadastro de local ⭐ MVP

**User Story**: Como admin, quero cadastrar um local completo, para que ele apareça no mapa com dados confiáveis.

**Acceptance Criteria**:

1. WHEN o admin faz `POST /api/v1/admin/locais` com um corpo válido THEN the system SHALL gravar o local com `situacao = ATIVO`, `criado_por` e `atualizado_por` com o id do admin e as datas do servidor, sem login de loja, e responder 201 com `Location` e o local completo <!-- GLOC-12 -->
2. The system SHALL exigir `nome` (2 a 200), `descricao` (até 2000), `categoriaId`, `endereco.logradouro`, `endereco.bairro`, `endereco.cidade`, `endereco.uf` (2 letras), `endereco.cep` (8 dígitos, com ou sem hífen), `latitude` (-90 a 90) e `longitude` (-180 a 180); cada um que faltar ou estiver fora da regra dá 400 com o campo em `campos` <!-- GLOC-13 -->
3. The system SHALL aceitar como opcionais `endereco.numero` (até 20), `endereco.complemento` (até 100), `horarios`, `faixaPreco` (`BAIXO`, `MEDIO`, `ALTO`, `MUITO_ALTO`) e `fotos` <!-- GLOC-14 -->
4. IF `categoriaId` não existe THEN the system SHALL responder 400 com `campos.categoriaId` <!-- GLOC-15 -->
5. The system SHALL validar cada horário: `diaSemana` de `SEGUNDA` a `DOMINGO`, `abre` e `fecha` em `HH:mm`, `abre` diferente de `fecha`; `fecha` menor que `abre` quer dizer que passa da meia-noite; IF duas faixas se sobrepõem, inclusive uma que passa da meia-noite com a do dia seguinte THEN 400 com `campos.horarios` <!-- GLOC-16 -->
6. The system SHALL aceitar de 0 a 10 `fotos`, cada uma uma chave do R2 não vazia e sem repetir; a primeira é a capa; IF passar de 10 ou repetir THEN 400 com `campos.fotos` <!-- GLOC-17 -->
7. IF a categoria é `evento` THEN the system SHALL exigir `inicio` e `fim` (data e hora com fuso), com `fim` depois de `inicio`, e recusar `horarios` não vazio; IF a categoria não é `evento` e vier `inicio` ou `fim` THEN 400 com o campo <!-- GLOC-18 -->
8. The system SHALL permitir dois locais com o mesmo nome <!-- GLOC-19 -->
9. The system SHALL ignorar no corpo os campos que o servidor define (`id`, `situacao`, `criadoPor`, `criadoEm` e os demais) <!-- GLOC-20 -->

---

### P1: Consulta pelo admin ⭐ MVP

**Acceptance Criteria**:

1. WHEN o admin chama `GET /api/v1/admin/locais` THEN the system SHALL devolver uma página `{ itens, pagina, tamanho, totalItens, totalPaginas }` ordenada por `nome`, com locais ativos e desativados, eventos encerrados e lojas <!-- GLOC-21 -->
2. The system SHALL filtrar por `situacao`, `categoriaId` e `nome` (contém, sem diferenciar maiúsculas e acentos) quando informados <!-- GLOC-22 -->
3. The system SHALL usar `pagina = 0` e `tamanho = 20` por padrão; IF `pagina < 0`, `tamanho < 1` ou `tamanho > 100` THEN 400 <!-- GLOC-23 -->
4. WHEN o admin chama `GET /api/v1/admin/locais/{id}` THEN the system SHALL devolver o local completo, com fotos (URL pública quando o R2 estiver configurado), horários, histórico (`criadoPor`, `criadoEm`, `atualizadoPor`, `atualizadoEm`, `desativadoPor`, `desativadoEm`) e se é loja; IF o id não existe THEN 404 <!-- GLOC-24 -->

---

### P1: Edição de local ⭐ MVP

**Acceptance Criteria**:

1. WHEN o admin faz `PUT /api/v1/admin/locais/{id}` com corpo válido THEN the system SHALL substituir todos os dados editáveis, atualizar `atualizado_por` e `atualizado_em`, e responder 200 com o local <!-- GLOC-25 -->
2. The system SHALL aplicar no `PUT` as mesmas validações do cadastro (GLOC-13 a GLOC-18); um corpo inválido dá 400 e não altera nada <!-- GLOC-26 -->
3. IF o id não existe THEN the system SHALL responder 404 <!-- GLOC-27 -->
4. The system SHALL permitir editar um local desativado sem reativá-lo <!-- GLOC-28 -->
5. WHEN o local editado é uma loja THEN the system SHALL alterar só os dados do local, sem mexer no login da loja (`DadosDeAcesso`) <!-- GLOC-29 -->

---

### P1: Desativação e reativação ⭐ MVP

**Acceptance Criteria**:

1. WHEN o admin faz `POST /api/v1/admin/locais/{id}/desativacao` THEN the system SHALL mudar `situacao` para `DESATIVADO`, gravar `desativado_por` e `desativado_em`, e responder 204; repetir não altera nada <!-- GLOC-30 -->
2. WHEN o admin faz `DELETE /api/v1/admin/locais/{id}/desativacao` THEN the system SHALL voltar `situacao` para `ATIVO`, limpar `desativado_por` e `desativado_em`, e responder 204; repetir não altera nada <!-- GLOC-31 -->
3. The system SHALL nunca apagar a linha do local, os horários ou as fotos ao desativar <!-- GLOC-32 -->
4. WHEN uma loja é desativada THEN the system SHALL manter o login da loja funcionando; o status da conta não muda <!-- GLOC-33 -->
5. IF o id não existe THEN the system SHALL responder 404 <!-- GLOC-34 -->

---

### P1: Descoberta e novas interações ⭐ MVP

**Acceptance Criteria**:

1. WHEN o mapa consulta `/api/v1/locais/area` ou `/api/v1/locais/proximos` THEN the system SHALL devolver só locais com posição, `situacao = ATIVO` e que não sejam evento encerrado (`fim IS NULL OR fim > now()`) <!-- GLOC-35 -->
2. The system SHALL mostrar o evento futuro no mapa desde o cadastro <!-- GLOC-36 -->
3. The system SHALL oferecer em `locais` a interface pública `DisponibilidadeDeLocal.aceitaInteracao(localId)`, que devolve `false` para local inexistente, desativado ou evento encerrado, e `true` nos outros casos <!-- GLOC-37 -->
4. The system SHALL manter as linhas existentes em `local` iguais e com `situacao = ATIVO` depois da migração <!-- GLOC-38 -->

---

### P2: Correção da integração com o R2 (pré-requisito)

**Acceptance Criteria**:

1. The system SHALL compilar com a dependência do AWS SDK S3 declarada no `pom.xml` <!-- GLOC-39 -->
2. WHEN as variáveis do R2 não existem THEN the system SHALL subir, e os testes rodarem, sem os beans do R2; as fotos saem só com a chave <!-- GLOC-40 -->
3. WHEN as variáveis existem THEN the system SHALL usar um único endpoint para `S3Client` e `S3Presigner`, configurado por `R2Propriedades` <!-- GLOC-41 -->

---

## Requirement Traceability

| ID | Story | Task |
| -- | ----- | ---- |
| GLOC-01 a GLOC-06 | Conta de administrador | T1 |
| GLOC-07 a GLOC-09 | Rotas restritas | T2 |
| GLOC-10, GLOC-38 | Categorias / migração | T3 |
| GLOC-11 | Categorias | T4 |
| GLOC-12 a GLOC-24 | Cadastro e consulta | T5 |
| GLOC-25 a GLOC-29 | Edição | T6 |
| GLOC-30 a GLOC-34 | Desativação | T7 |
| GLOC-35 a GLOC-37 | Descoberta | T8 |
| GLOC-39 a GLOC-41 | R2 | T0 |

## Success Criteria

- [ ] `./mvnw verify` verde com PostGIS em Docker, sem as variáveis do R2.
- [ ] `ModularidadeTests` verde: `administracao` e `locais` não dependem um do outro.
- [ ] O Swagger mostra as rotas novas, com cadeado nas de `/admin/**`.
- [ ] As migrações novas aplicadas no Supabase só depois dos testes, sem alterar as que já rodaram.
