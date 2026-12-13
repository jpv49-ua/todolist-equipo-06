--
-- PostgreSQL database dump
--

\restrict E1hi7UQ9J16Auo4Smj7tufF0D1ehu9N4zpP1q9EXRboFMqwXMmYB5scjut3nbN5

-- Dumped from database version 13.23 (Debian 13.23-1.pgdg13+1)
-- Dumped by pg_dump version 13.23 (Debian 13.23-1.pgdg13+1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: categorias; Type: TABLE; Schema: public; Owner: mads
--

CREATE TABLE public.categorias (
    id bigint NOT NULL,
    nombre character varying(255) NOT NULL,
    color character varying(255) DEFAULT 'GRIS'::character varying NOT NULL,
    usuario_id bigint,
    equipo_id bigint,
    github_label_id character varying(100),
    github_label_nombre character varying(255),
    github_label_color character varying(20)
);


ALTER TABLE public.categorias OWNER TO mads;

--
-- Name: categorias_id_seq; Type: SEQUENCE; Schema: public; Owner: mads
--

CREATE SEQUENCE public.categorias_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


ALTER TABLE public.categorias_id_seq OWNER TO mads;

--
-- Name: categorias_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: mads
--

ALTER SEQUENCE public.categorias_id_seq OWNED BY public.categorias.id;


--
-- Name: equipo_usuario; Type: TABLE; Schema: public; Owner: mads
--

CREATE TABLE public.equipo_usuario (
    fk_equipo bigint NOT NULL,
    fk_usuario bigint NOT NULL
);


ALTER TABLE public.equipo_usuario OWNER TO mads;

--
-- Name: equipos; Type: TABLE; Schema: public; Owner: mads
--

CREATE TABLE public.equipos (
    id bigint NOT NULL,
    nombre character varying(255) NOT NULL,
    administrador_id bigint,
    password character varying(255),
    limite_en_progreso integer,
    github_repo character varying(140),
    github_sincronizado_en timestamp without time zone,
    github_proyecto character varying(255),
    github_proyecto_id character varying(100),
    github_campo_estado_id character varying(100),
    github_columna_todo character varying(100),
    github_columna_progreso character varying(100),
    github_columna_hecha character varying(100),
    github_campo_inicio_id character varying(100),
    github_campo_fin_id character varying(100),
    github_campo_prioridad_id character varying(100),
    github_prioridad_alta character varying(100),
    github_prioridad_media character varying(100),
    github_prioridad_baja character varying(100)
);


ALTER TABLE public.equipos OWNER TO mads;

--
-- Name: equipos_id_seq; Type: SEQUENCE; Schema: public; Owner: mads
--

CREATE SEQUENCE public.equipos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


ALTER TABLE public.equipos_id_seq OWNER TO mads;

--
-- Name: equipos_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: mads
--

ALTER SEQUENCE public.equipos_id_seq OWNED BY public.equipos.id;


--
-- Name: hitos; Type: TABLE; Schema: public; Owner: mads
--

CREATE TABLE public.hitos (
    id bigint NOT NULL,
    nombre character varying(255) NOT NULL,
    descripcion text,
    fecha_limite date,
    cerrado boolean DEFAULT false NOT NULL,
    equipo_id bigint NOT NULL,
    github_milestone integer,
    github_actualizado_en timestamp without time zone,
    github_huella character varying(64),
    github_pendiente boolean DEFAULT false NOT NULL,
    actualizado_en timestamp without time zone DEFAULT now() NOT NULL
);


ALTER TABLE public.hitos OWNER TO mads;

--
-- Name: hitos_id_seq; Type: SEQUENCE; Schema: public; Owner: mads
--

CREATE SEQUENCE public.hitos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


ALTER TABLE public.hitos_id_seq OWNER TO mads;

--
-- Name: hitos_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: mads
--

ALTER SEQUENCE public.hitos_id_seq OWNED BY public.hitos.id;


--
-- Name: rol_usuario; Type: TABLE; Schema: public; Owner: mads
--

CREATE TABLE public.rol_usuario (
    fk_rol bigint NOT NULL,
    fk_usuario bigint NOT NULL
);


ALTER TABLE public.rol_usuario OWNER TO mads;

--
-- Name: roles_equipo; Type: TABLE; Schema: public; Owner: mads
--

CREATE TABLE public.roles_equipo (
    id bigint NOT NULL,
    nombre character varying(255) NOT NULL,
    equipo_id bigint NOT NULL
);


ALTER TABLE public.roles_equipo OWNER TO mads;

--
-- Name: roles_equipo_id_seq; Type: SEQUENCE; Schema: public; Owner: mads
--

CREATE SEQUENCE public.roles_equipo_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


ALTER TABLE public.roles_equipo_id_seq OWNER TO mads;

--
-- Name: roles_equipo_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: mads
--

ALTER SEQUENCE public.roles_equipo_id_seq OWNED BY public.roles_equipo.id;


--
-- Name: solicitudes_equipo; Type: TABLE; Schema: public; Owner: mads
--

CREATE TABLE public.solicitudes_equipo (
    id bigint NOT NULL,
    equipo_id bigint NOT NULL,
    usuario_id bigint NOT NULL,
    estado character varying(255) NOT NULL
);


ALTER TABLE public.solicitudes_equipo OWNER TO mads;

--
-- Name: solicitudes_equipo_id_seq; Type: SEQUENCE; Schema: public; Owner: mads
--

CREATE SEQUENCE public.solicitudes_equipo_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


ALTER TABLE public.solicitudes_equipo_id_seq OWNER TO mads;

--
-- Name: solicitudes_equipo_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: mads
--

ALTER SEQUENCE public.solicitudes_equipo_id_seq OWNED BY public.solicitudes_equipo.id;


--
-- Name: tarea_categoria; Type: TABLE; Schema: public; Owner: mads
--

CREATE TABLE public.tarea_categoria (
    fk_tarea bigint NOT NULL,
    fk_categoria bigint NOT NULL
);


ALTER TABLE public.tarea_categoria OWNER TO mads;

--
-- Name: tarea_responsable; Type: TABLE; Schema: public; Owner: mads
--

CREATE TABLE public.tarea_responsable (
    fk_tarea bigint NOT NULL,
    fk_usuario bigint NOT NULL
);


ALTER TABLE public.tarea_responsable OWNER TO mads;

--
-- Name: tareas; Type: TABLE; Schema: public; Owner: mads
--

CREATE TABLE public.tareas (
    id bigint NOT NULL,
    titulo character varying(255) NOT NULL,
    usuario_id bigint,
    descripcion text,
    equipo_id bigint,
    estado character varying(255) DEFAULT 'TODO'::character varying NOT NULL,
    destacada boolean DEFAULT false NOT NULL,
    prioridad character varying(255),
    fecha_inicio date,
    fecha_fin date,
    creada_por_id bigint,
    github_autor character varying(39),
    creada_en timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    actualizada_en timestamp without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    hito_id bigint,
    posicion integer,
    github_issue integer,
    github_actualizada_en timestamp without time zone,
    github_huella character varying(64),
    github_pendiente boolean DEFAULT false NOT NULL,
    github_pendiente_usuario_id bigint,
    github_item_id character varying(100),
    github_tablero_actualizada_en timestamp without time zone,
    github_cerrada_por_pr integer,
    github_ajenos character varying(500),
    recurrencia character varying(255),
    completada_en timestamp without time zone
);


ALTER TABLE public.tareas OWNER TO mads;

--
-- Name: tareas_id_seq; Type: SEQUENCE; Schema: public; Owner: mads
--

CREATE SEQUENCE public.tareas_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


ALTER TABLE public.tareas_id_seq OWNER TO mads;

--
-- Name: tareas_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: mads
--

ALTER SEQUENCE public.tareas_id_seq OWNED BY public.tareas.id;


--
-- Name: usuarios; Type: TABLE; Schema: public; Owner: mads
--

CREATE TABLE public.usuarios (
    id bigint NOT NULL,
    admin boolean NOT NULL,
    bloqueado boolean NOT NULL,
    email character varying(255) NOT NULL,
    fecha_nacimiento date,
    nombre character varying(255),
    password character varying(255),
    github_login character varying(39),
    github_token text,
    github_refresh_token text,
    github_token_caduca timestamp without time zone,
    github_refresh_caduca timestamp without time zone
);


ALTER TABLE public.usuarios OWNER TO mads;

--
-- Name: usuarios_id_seq; Type: SEQUENCE; Schema: public; Owner: mads
--

CREATE SEQUENCE public.usuarios_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


ALTER TABLE public.usuarios_id_seq OWNER TO mads;

--
-- Name: usuarios_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: mads
--

ALTER SEQUENCE public.usuarios_id_seq OWNED BY public.usuarios.id;


--
-- Name: categorias id; Type: DEFAULT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.categorias ALTER COLUMN id SET DEFAULT nextval('public.categorias_id_seq'::regclass);


--
-- Name: equipos id; Type: DEFAULT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.equipos ALTER COLUMN id SET DEFAULT nextval('public.equipos_id_seq'::regclass);


--
-- Name: hitos id; Type: DEFAULT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.hitos ALTER COLUMN id SET DEFAULT nextval('public.hitos_id_seq'::regclass);


--
-- Name: roles_equipo id; Type: DEFAULT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.roles_equipo ALTER COLUMN id SET DEFAULT nextval('public.roles_equipo_id_seq'::regclass);


--
-- Name: solicitudes_equipo id; Type: DEFAULT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.solicitudes_equipo ALTER COLUMN id SET DEFAULT nextval('public.solicitudes_equipo_id_seq'::regclass);


--
-- Name: tareas id; Type: DEFAULT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tareas ALTER COLUMN id SET DEFAULT nextval('public.tareas_id_seq'::regclass);


--
-- Name: usuarios id; Type: DEFAULT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.usuarios ALTER COLUMN id SET DEFAULT nextval('public.usuarios_id_seq'::regclass);


--
-- Name: categorias categorias_pkey; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.categorias
    ADD CONSTRAINT categorias_pkey PRIMARY KEY (id);


--
-- Name: equipo_usuario equipo_usuario_pkey; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.equipo_usuario
    ADD CONSTRAINT equipo_usuario_pkey PRIMARY KEY (fk_equipo, fk_usuario);


--
-- Name: equipos equipos_github_repo_unico; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.equipos
    ADD CONSTRAINT equipos_github_repo_unico UNIQUE (github_repo);


--
-- Name: equipos equipos_pkey; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.equipos
    ADD CONSTRAINT equipos_pkey PRIMARY KEY (id);


--
-- Name: hitos hitos_equipo_github_milestone_key; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.hitos
    ADD CONSTRAINT hitos_equipo_github_milestone_key UNIQUE (equipo_id, github_milestone);


--
-- Name: hitos hitos_equipo_milestone_unico; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.hitos
    ADD CONSTRAINT hitos_equipo_milestone_unico UNIQUE (equipo_id, github_milestone);


--
-- Name: hitos hitos_pkey; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.hitos
    ADD CONSTRAINT hitos_pkey PRIMARY KEY (id);


--
-- Name: rol_usuario rol_usuario_pkey; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.rol_usuario
    ADD CONSTRAINT rol_usuario_pkey PRIMARY KEY (fk_rol, fk_usuario);


--
-- Name: roles_equipo roles_equipo_pkey; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.roles_equipo
    ADD CONSTRAINT roles_equipo_pkey PRIMARY KEY (id);


--
-- Name: solicitudes_equipo solicitudes_equipo_pkey; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.solicitudes_equipo
    ADD CONSTRAINT solicitudes_equipo_pkey PRIMARY KEY (id);


--
-- Name: tarea_categoria tarea_categoria_pkey; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tarea_categoria
    ADD CONSTRAINT tarea_categoria_pkey PRIMARY KEY (fk_tarea, fk_categoria);


--
-- Name: tarea_responsable tarea_responsable_pkey; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tarea_responsable
    ADD CONSTRAINT tarea_responsable_pkey PRIMARY KEY (fk_tarea, fk_usuario);


--
-- Name: tareas tareas_equipo_issue_unica; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tareas
    ADD CONSTRAINT tareas_equipo_issue_unica UNIQUE (equipo_id, github_issue);


--
-- Name: tareas tareas_pkey; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tareas
    ADD CONSTRAINT tareas_pkey PRIMARY KEY (id);


--
-- Name: usuarios usuarios_github_login_key; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT usuarios_github_login_key UNIQUE (github_login);


--
-- Name: usuarios usuarios_pkey; Type: CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.usuarios
    ADD CONSTRAINT usuarios_pkey PRIMARY KEY (id);


--
-- Name: categorias fk_categorias_equipo; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.categorias
    ADD CONSTRAINT fk_categorias_equipo FOREIGN KEY (equipo_id) REFERENCES public.equipos(id);


--
-- Name: categorias fk_categorias_usuario; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.categorias
    ADD CONSTRAINT fk_categorias_usuario FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: equipos fk_equipos_administrador; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.equipos
    ADD CONSTRAINT fk_equipos_administrador FOREIGN KEY (administrador_id) REFERENCES public.usuarios(id);


--
-- Name: hitos fk_hitos_equipo; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.hitos
    ADD CONSTRAINT fk_hitos_equipo FOREIGN KEY (equipo_id) REFERENCES public.equipos(id);


--
-- Name: rol_usuario fk_rol_usuario_rol; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.rol_usuario
    ADD CONSTRAINT fk_rol_usuario_rol FOREIGN KEY (fk_rol) REFERENCES public.roles_equipo(id);


--
-- Name: rol_usuario fk_rol_usuario_usuario; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.rol_usuario
    ADD CONSTRAINT fk_rol_usuario_usuario FOREIGN KEY (fk_usuario) REFERENCES public.usuarios(id);


--
-- Name: roles_equipo fk_roles_equipo_equipo; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.roles_equipo
    ADD CONSTRAINT fk_roles_equipo_equipo FOREIGN KEY (equipo_id) REFERENCES public.equipos(id);


--
-- Name: solicitudes_equipo fk_solicitudes_equipo_equipo; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.solicitudes_equipo
    ADD CONSTRAINT fk_solicitudes_equipo_equipo FOREIGN KEY (equipo_id) REFERENCES public.equipos(id);


--
-- Name: solicitudes_equipo fk_solicitudes_equipo_usuario; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.solicitudes_equipo
    ADD CONSTRAINT fk_solicitudes_equipo_usuario FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: tarea_categoria fk_tarea_categoria_categoria; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tarea_categoria
    ADD CONSTRAINT fk_tarea_categoria_categoria FOREIGN KEY (fk_categoria) REFERENCES public.categorias(id);


--
-- Name: tarea_categoria fk_tarea_categoria_tarea; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tarea_categoria
    ADD CONSTRAINT fk_tarea_categoria_tarea FOREIGN KEY (fk_tarea) REFERENCES public.tareas(id);


--
-- Name: tarea_responsable fk_tarea_responsable_tarea; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tarea_responsable
    ADD CONSTRAINT fk_tarea_responsable_tarea FOREIGN KEY (fk_tarea) REFERENCES public.tareas(id);


--
-- Name: tarea_responsable fk_tarea_responsable_usuario; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tarea_responsable
    ADD CONSTRAINT fk_tarea_responsable_usuario FOREIGN KEY (fk_usuario) REFERENCES public.usuarios(id);


--
-- Name: tareas fk_tareas_creada_por; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tareas
    ADD CONSTRAINT fk_tareas_creada_por FOREIGN KEY (creada_por_id) REFERENCES public.usuarios(id);


--
-- Name: tareas fk_tareas_equipo; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tareas
    ADD CONSTRAINT fk_tareas_equipo FOREIGN KEY (equipo_id) REFERENCES public.equipos(id);


--
-- Name: tareas fk_tareas_hito; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tareas
    ADD CONSTRAINT fk_tareas_hito FOREIGN KEY (hito_id) REFERENCES public.hitos(id);


--
-- Name: tareas fkdmoaxl7yv4q6vkc9h32wvbddr; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tareas
    ADD CONSTRAINT fkdmoaxl7yv4q6vkc9h32wvbddr FOREIGN KEY (usuario_id) REFERENCES public.usuarios(id);


--
-- Name: equipo_usuario fkk4y9gec15ccnirp3r7w29o66p; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.equipo_usuario
    ADD CONSTRAINT fkk4y9gec15ccnirp3r7w29o66p FOREIGN KEY (fk_equipo) REFERENCES public.equipos(id);


--
-- Name: equipo_usuario fksabsvjgvfuen6hmyg7gn7oq4v; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.equipo_usuario
    ADD CONSTRAINT fksabsvjgvfuen6hmyg7gn7oq4v FOREIGN KEY (fk_usuario) REFERENCES public.usuarios(id);


--
-- Name: tareas tareas_github_pendiente_usuario_fk; Type: FK CONSTRAINT; Schema: public; Owner: mads
--

ALTER TABLE ONLY public.tareas
    ADD CONSTRAINT tareas_github_pendiente_usuario_fk FOREIGN KEY (github_pendiente_usuario_id) REFERENCES public.usuarios(id);


--
-- PostgreSQL database dump complete
--

\unrestrict E1hi7UQ9J16Auo4Smj7tufF0D1ehu9N4zpP1q9EXRboFMqwXMmYB5scjut3nbN5

