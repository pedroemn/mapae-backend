-- Conta de administrador (spec gestao-de-locais: GLOC-01, AD-040).
-- Escreva sempre public.: durante as migracoes, o schema padrao e o flyway (AD-024).
-- Nenhum admin e criado aqui: a primeira conta nasce na subida, com as variaveis do ambiente (AD-010).

CREATE TABLE public.administrador (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username        VARCHAR(30)  NOT NULL,
    nome            VARCHAR(200) NOT NULL,
    email           VARCHAR(254) NOT NULL,
    senha_hash      VARCHAR(100) NOT NULL,
    primeiro_acesso BOOLEAN      NOT NULL DEFAULT true,
    status          VARCHAR(20)  NOT NULL DEFAULT 'ATIVO',
    tipo_perfil     VARCHAR(20)  NOT NULL DEFAULT 'ADMIN',
    criado_em       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizado_em   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_administrador_status CHECK (status IN ('ATIVO', 'INATIVO', 'BLOQUEADO')),
    CONSTRAINT ck_administrador_tipo_perfil CHECK (tipo_perfil = 'ADMIN')
);

-- Unicos sem diferenciar maiusculas
CREATE UNIQUE INDEX uq_administrador_username ON public.administrador (lower(username));
CREATE UNIQUE INDEX uq_administrador_email ON public.administrador (lower(email));

-- Bloqueia a API de dados do Supabase; o backend e dono da tabela e nao e afetado (AD-024).
ALTER TABLE public.administrador ENABLE ROW LEVEL SECURITY;

INSERT INTO public.migracao (nome) VALUES ('V20261129120000__criar_administrador');
