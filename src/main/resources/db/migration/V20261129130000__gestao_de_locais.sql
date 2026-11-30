-- Gestao administrativa de locais (spec gestao-de-locais: GLOC-10 e GLOC-38, AD-044 a AD-049).
-- Escreva sempre public.: durante as migracoes, o schema padrao e o flyway (AD-024).
-- As colunas novas de local sao anulaveis: os locais ja gravados nao tem esses dados, e a
-- obrigatoriedade fica na API e no servico (AD-045). O banco garante formato e chaves.

-- Categorias fixas; mudar a lista e uma nova migracao (AD-044)
CREATE TABLE public.categoria (
    id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    slug  VARCHAR(40) NOT NULL,
    nome  VARCHAR(60) NOT NULL,
    icone VARCHAR(40) NOT NULL,
    CONSTRAINT uq_categoria_slug UNIQUE (slug)
);

INSERT INTO public.categoria (slug, nome, icone) VALUES
    ('restaurante', 'Restaurante', 'restaurante'),
    ('bar', 'Bar', 'bar'),
    ('cafe', 'Café e lanchonete', 'cafe'),
    ('praia', 'Praia', 'praia'),
    ('ponto-turistico', 'Ponto turístico', 'ponto-turistico'),
    ('casa-de-show', 'Casa de show e balada', 'casa-de-show'),
    ('parque', 'Parque e praça', 'parque'),
    ('shopping', 'Shopping e compras', 'shopping'),
    ('cultura', 'Museu e cultura', 'cultura'),
    ('evento', 'Evento', 'evento'),
    ('outro', 'Outro', 'outro');

ALTER TABLE public.categoria ENABLE ROW LEVEL SECURITY;

-- Dados do local. O cep ja existe (conta da loja) e e reaproveitado no endereco.
-- criado_em e atualizado_em pertencem a conta da loja, por isso o historico do local
-- tem nomes proprios. Os ids de admin nao tem chave estrangeira: outro modulo (AD-005).
ALTER TABLE public.local
    ADD COLUMN descricao           VARCHAR(2000),
    ADD COLUMN categoria_id        BIGINT,
    ADD COLUMN logradouro          VARCHAR(200),
    ADD COLUMN numero              VARCHAR(20),
    ADD COLUMN complemento         VARCHAR(100),
    ADD COLUMN bairro              VARCHAR(100),
    ADD COLUMN cidade              VARCHAR(100),
    ADD COLUMN uf                  VARCHAR(2),
    ADD COLUMN faixa_preco         VARCHAR(20),
    ADD COLUMN inicio              TIMESTAMPTZ,
    ADD COLUMN fim                 TIMESTAMPTZ,
    ADD COLUMN situacao            VARCHAR(20) NOT NULL DEFAULT 'ATIVO',
    ADD COLUMN criado_por          BIGINT,
    ADD COLUMN atualizado_por      BIGINT,
    ADD COLUMN desativado_por      BIGINT,
    ADD COLUMN local_criado_em     TIMESTAMPTZ,
    ADD COLUMN local_atualizado_em TIMESTAMPTZ,
    ADD COLUMN desativado_em       TIMESTAMPTZ,
    ADD CONSTRAINT fk_local_categoria FOREIGN KEY (categoria_id) REFERENCES public.categoria (id),
    ADD CONSTRAINT ck_local_uf CHECK (uf ~ '^[A-Z]{2}$'),
    ADD CONSTRAINT ck_local_faixa_preco CHECK (faixa_preco IN ('BAIXO', 'MEDIO', 'ALTO', 'MUITO_ALTO')),
    ADD CONSTRAINT ck_local_periodo CHECK (inicio IS NULL OR fim IS NULL OR fim > inicio),
    ADD CONSTRAINT ck_local_situacao CHECK (situacao IN ('ATIVO', 'DESATIVADO'));

-- Filtro da descoberta (AD-048)
CREATE INDEX idx_local_situacao ON public.local (situacao);

-- Horarios de funcionamento; fecha menor que abre passa da meia-noite (AD-046).
-- A sobreposicao entre faixas e validada no servico.
CREATE TABLE public.local_horario (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    local_id   BIGINT      NOT NULL REFERENCES public.local (id) ON DELETE CASCADE,
    dia_semana VARCHAR(10) NOT NULL,
    abre       TIME        NOT NULL,
    fecha      TIME        NOT NULL,
    CONSTRAINT ck_local_horario_dia CHECK (dia_semana IN
        ('SEGUNDA', 'TERCA', 'QUARTA', 'QUINTA', 'SEXTA', 'SABADO', 'DOMINGO')),
    CONSTRAINT ck_local_horario_faixa CHECK (abre <> fecha)
);

CREATE INDEX idx_local_horario_local ON public.local_horario (local_id);

ALTER TABLE public.local_horario ENABLE ROW LEVEL SECURITY;

-- Fotos: a chave do objeto no R2 e a ordem; a ordem 0 e a capa (AD-046).
-- Os unicos sao conferidos no fim da transacao, para a edicao poder reordenar as fotos.
CREATE TABLE public.local_foto (
    id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    local_id BIGINT       NOT NULL REFERENCES public.local (id) ON DELETE CASCADE,
    chave    VARCHAR(500) NOT NULL,
    ordem    INTEGER      NOT NULL,
    CONSTRAINT ck_local_foto_chave CHECK (btrim(chave) <> ''),
    CONSTRAINT ck_local_foto_ordem CHECK (ordem BETWEEN 0 AND 9),
    CONSTRAINT uq_local_foto_chave UNIQUE (local_id, chave) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT uq_local_foto_ordem UNIQUE (local_id, ordem) DEFERRABLE INITIALLY DEFERRED
);

ALTER TABLE public.local_foto ENABLE ROW LEVEL SECURITY;

INSERT INTO public.migracao (nome) VALUES ('V20261129130000__gestao_de_locais');
