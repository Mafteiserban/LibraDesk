-- =====================================================================
-- LibraDesk - schema PostgreSQL
-- Rulare:  psql -U postgres -c "CREATE DATABASE libradesk_db;"
--          psql -U postgres -d libradesk_db -f schema.sql
-- (Aplicatia creeaza oricum tabelele automat la pornire, prin DatabaseManager.)
-- =====================================================================

CREATE TABLE IF NOT EXISTS publicatii (
    id SERIAL PRIMARY KEY,
    cod_cota VARCHAR(40) UNIQUE NOT NULL,
    tip_publicatie VARCHAR(20) NOT NULL CHECK (tip_publicatie IN ('CARTE', 'REVISTA')),
    titlu VARCHAR(200) NOT NULL,
    an_aparitie INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DISPONIBIL',
    -- Coloane specifice pentru Carte (NULL daca este Revista)
    autor VARCHAR(120),
    gen_literar VARCHAR(60),
    -- Coloane specifice pentru Revista (NULL daca este Carte)
    numar_editie INTEGER,
    periodicitate VARCHAR(40)
);

CREATE TABLE IF NOT EXISTS cititori (
    id SERIAL PRIMARY KEY,
    marca_student VARCHAR(30) UNIQUE NOT NULL,
    nume_complet VARCHAR(120) NOT NULL,
    email VARCHAR(120) NOT NULL
);

CREATE TABLE IF NOT EXISTS imprumuturi (
    id SERIAL PRIMARY KEY,
    publicatie_id INTEGER NOT NULL REFERENCES publicatii(id) ON DELETE RESTRICT,
    cititor_id INTEGER NOT NULL REFERENCES cititori(id) ON DELETE RESTRICT,
    data_imprumut DATE NOT NULL DEFAULT CURRENT_DATE,
    data_scadenta DATE NOT NULL,
    restituit BOOLEAN NOT NULL DEFAULT FALSE
);

-- O publicatie poate avea un singur imprumut activ (nerestituit) la un moment dat
CREATE UNIQUE INDEX IF NOT EXISTS ux_imprumut_activ
    ON imprumuturi(publicatie_id) WHERE restituit = FALSE;

-- Cititori demonstrativi (aplicatia ii adauga si singura daca tabela este goala)
INSERT INTO cititori (marca_student, nume_complet, email) VALUES
    ('ID-2025-001', 'Ana Popescu', 'ana.popescu@student.unitbv.ro'),
    ('ID-2025-002', 'Mihai Ionescu', 'mihai.ionescu@student.unitbv.ro'),
    ('ID-2025-003', 'Elena Dumitrescu', 'elena.dumitrescu@student.unitbv.ro')
ON CONFLICT (marca_student) DO NOTHING;
