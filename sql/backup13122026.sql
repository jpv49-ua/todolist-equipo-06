--
-- PostgreSQL database dump
--

\restrict VwUIRXfL7VJ8kIRiznGLlO3eiEwGK9uMAyylVyPAVV6Au0RXm3qC6HTaXdpjDWU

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

ALTER TABLE ONLY public.tareas DROP CONSTRAINT tareas_github_pendiente_usuario_fk;
ALTER TABLE ONLY public.equipo_usuario DROP CONSTRAINT fksabsvjgvfuen6hmyg7gn7oq4v;
ALTER TABLE ONLY public.equipo_usuario DROP CONSTRAINT fkk4y9gec15ccnirp3r7w29o66p;
ALTER TABLE ONLY public.tareas DROP CONSTRAINT fkdmoaxl7yv4q6vkc9h32wvbddr;
ALTER TABLE ONLY public.tareas DROP CONSTRAINT fk_tareas_hito;
ALTER TABLE ONLY public.tareas DROP CONSTRAINT fk_tareas_equipo;
ALTER TABLE ONLY public.tareas DROP CONSTRAINT fk_tareas_creada_por;
ALTER TABLE ONLY public.tarea_responsable DROP CONSTRAINT fk_tarea_responsable_usuario;
ALTER TABLE ONLY public.tarea_responsable DROP CONSTRAINT fk_tarea_responsable_tarea;
ALTER TABLE ONLY public.tarea_categoria DROP CONSTRAINT fk_tarea_categoria_tarea;
ALTER TABLE ONLY public.tarea_categoria DROP CONSTRAINT fk_tarea_categoria_categoria;
ALTER TABLE ONLY public.solicitudes_equipo DROP CONSTRAINT fk_solicitudes_equipo_usuario;
ALTER TABLE ONLY public.solicitudes_equipo DROP CONSTRAINT fk_solicitudes_equipo_equipo;
ALTER TABLE ONLY public.roles_equipo DROP CONSTRAINT fk_roles_equipo_equipo;
ALTER TABLE ONLY public.rol_usuario DROP CONSTRAINT fk_rol_usuario_usuario;
ALTER TABLE ONLY public.rol_usuario DROP CONSTRAINT fk_rol_usuario_rol;
ALTER TABLE ONLY public.hitos DROP CONSTRAINT fk_hitos_equipo;
ALTER TABLE ONLY public.equipos DROP CONSTRAINT fk_equipos_administrador;
ALTER TABLE ONLY public.categorias DROP CONSTRAINT fk_categorias_usuario;
ALTER TABLE ONLY public.categorias DROP CONSTRAINT fk_categorias_equipo;
ALTER TABLE ONLY public.usuarios DROP CONSTRAINT usuarios_pkey;
ALTER TABLE ONLY public.usuarios DROP CONSTRAINT usuarios_github_login_key;
ALTER TABLE ONLY public.tareas DROP CONSTRAINT tareas_pkey;
ALTER TABLE ONLY public.tareas DROP CONSTRAINT tareas_equipo_issue_unica;
ALTER TABLE ONLY public.tarea_responsable DROP CONSTRAINT tarea_responsable_pkey;
ALTER TABLE ONLY public.tarea_categoria DROP CONSTRAINT tarea_categoria_pkey;
ALTER TABLE ONLY public.solicitudes_equipo DROP CONSTRAINT solicitudes_equipo_pkey;
ALTER TABLE ONLY public.roles_equipo DROP CONSTRAINT roles_equipo_pkey;
ALTER TABLE ONLY public.rol_usuario DROP CONSTRAINT rol_usuario_pkey;
ALTER TABLE ONLY public.hitos DROP CONSTRAINT hitos_pkey;
ALTER TABLE ONLY public.hitos DROP CONSTRAINT hitos_equipo_milestone_unico;
ALTER TABLE ONLY public.hitos DROP CONSTRAINT hitos_equipo_github_milestone_key;
ALTER TABLE ONLY public.equipos DROP CONSTRAINT equipos_pkey;
ALTER TABLE ONLY public.equipos DROP CONSTRAINT equipos_github_repo_unico;
ALTER TABLE ONLY public.equipo_usuario DROP CONSTRAINT equipo_usuario_pkey;
ALTER TABLE ONLY public.categorias DROP CONSTRAINT categorias_pkey;
ALTER TABLE public.usuarios ALTER COLUMN id DROP DEFAULT;
ALTER TABLE public.tareas ALTER COLUMN id DROP DEFAULT;
ALTER TABLE public.solicitudes_equipo ALTER COLUMN id DROP DEFAULT;
ALTER TABLE public.roles_equipo ALTER COLUMN id DROP DEFAULT;
ALTER TABLE public.hitos ALTER COLUMN id DROP DEFAULT;
ALTER TABLE public.equipos ALTER COLUMN id DROP DEFAULT;
ALTER TABLE public.categorias ALTER COLUMN id DROP DEFAULT;
DROP SEQUENCE public.usuarios_id_seq;
DROP TABLE public.usuarios;
DROP SEQUENCE public.tareas_id_seq;
DROP TABLE public.tareas;
DROP TABLE public.tarea_responsable;
DROP TABLE public.tarea_categoria;
DROP SEQUENCE public.solicitudes_equipo_id_seq;
DROP TABLE public.solicitudes_equipo;
DROP SEQUENCE public.roles_equipo_id_seq;
DROP TABLE public.roles_equipo;
DROP TABLE public.rol_usuario;
DROP SEQUENCE public.hitos_id_seq;
DROP TABLE public.hitos;
DROP SEQUENCE public.equipos_id_seq;
DROP TABLE public.equipos;
DROP TABLE public.equipo_usuario;
DROP SEQUENCE public.categorias_id_seq;
DROP TABLE public.categorias;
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
-- Data for Name: categorias; Type: TABLE DATA; Schema: public; Owner: mads
--

COPY public.categorias (id, nombre, color, usuario_id, equipo_id, github_label_id, github_label_nombre, github_label_color) FROM stdin;
1	Personal	AZUL	1	\N	\N	\N	\N
2	Trámites	NARANJA	1	\N	\N	\N	\N
3	Salud	VERDE	1	\N	\N	\N	\N
4	Backend	MORADO	\N	1	\N	\N	\N
5	Frontend	TURQUESA	\N	1	\N	\N	\N
6	Bugs	ROJO	\N	2	\N	\N	\N
7	Universidad	MORADO	3	\N	\N	\N	\N
8	Deporte	VERDE	4	\N	\N	\N	\N
9	Casa	NARANJA	5	\N	\N	\N	\N
10	Campaña	ROSA	\N	3	\N	\N	\N
11	Prensa	GRIS	\N	3	\N	\N	\N
12	Novela	ROSA	\N	4	\N	\N	\N
13	Ensayo	AZUL	\N	4	\N	\N	\N
\.


--
-- Data for Name: equipo_usuario; Type: TABLE DATA; Schema: public; Owner: mads
--

COPY public.equipo_usuario (fk_equipo, fk_usuario) FROM stdin;
1	1
1	3
1	4
2	1
2	5
2	3
3	4
3	5
4	3
4	5
\.


--
-- Data for Name: equipos; Type: TABLE DATA; Schema: public; Owner: mads
--

COPY public.equipos (id, nombre, administrador_id, password, limite_en_progreso, github_repo, github_sincronizado_en, github_proyecto, github_proyecto_id, github_campo_estado_id, github_columna_todo, github_columna_progreso, github_columna_hecha, github_campo_inicio_id, github_campo_fin_id, github_campo_prioridad_id, github_prioridad_alta, github_prioridad_media, github_prioridad_baja) FROM stdin;
2	App Móvil	5	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N
3	Marketing	4	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N
1	Proyecto Web	1	\N	2	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N
4	Club de Lectura	3	$2a$10$NdCu7zX/4/4XexctjCWyR.80sglYRSjJbBaP8oifNv.3nE9b4.sgm	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N	\N
\.


--
-- Data for Name: hitos; Type: TABLE DATA; Schema: public; Owner: mads
--

COPY public.hitos (id, nombre, descripcion, fecha_limite, cerrado, equipo_id, github_milestone, github_actualizado_en, github_huella, github_pendiente, actualizado_en) FROM stdin;
1	Prototipo	Modelo de datos y primeras pantallas	2026-12-02	t	1	\N	\N	\N	f	2026-12-16 08:00:00
2	Primera versión	Lo mínimo para publicar la web	2026-12-30	f	1	\N	\N	\N	f	2026-12-16 08:00:00
3	Beta	\N	2026-12-15	f	2	\N	\N	\N	f	2026-12-16 08:00:00
4	Lanzamiento	Campaña completa lista para el día del lanzamiento	2026-12-30	f	3	\N	\N	\N	f	2026-12-16 08:00:00
5	Lecturas de enero	\N	2027-01-05	f	4	\N	\N	\N	f	2026-12-16 08:00:00
\.


--
-- Data for Name: rol_usuario; Type: TABLE DATA; Schema: public; Owner: mads
--

COPY public.rol_usuario (fk_rol, fk_usuario) FROM stdin;
1	3
2	4
2	1
3	5
4	1
4	3
5	5
6	4
7	3
\.


--
-- Data for Name: roles_equipo; Type: TABLE DATA; Schema: public; Owner: mads
--

COPY public.roles_equipo (id, nombre, equipo_id) FROM stdin;
1	Frontend	1
2	Backend	1
3	Diseño	2
4	Desarrollo	2
5	Redes sociales	3
6	Contenidos	3
7	Moderadora	4
\.


--
-- Data for Name: solicitudes_equipo; Type: TABLE DATA; Schema: public; Owner: mads
--

COPY public.solicitudes_equipo (id, equipo_id, usuario_id, estado) FROM stdin;
1	4	1	PENDIENTE
2	4	4	RECHAZADA
3	4	5	ACEPTADA
\.


--
-- Data for Name: tarea_categoria; Type: TABLE DATA; Schema: public; Owner: mads
--

COPY public.tarea_categoria (fk_tarea, fk_categoria) FROM stdin;
1	1
2	1
2	2
3	3
4	2
5	1
10	4
11	5
12	4
13	4
13	5
14	4
15	5
16	6
17	6
19	6
26	1
27	2
30	7
32	7
34	8
38	9
41	4
44	1
47	7
49	5
20	10
21	11
22	10
43	10
50	10
50	11
51	1
53	3
54	2
56	2
57	1
60	1
62	4
63	4
64	5
65	5
66	6
67	6
68	12
68	13
70	12
\.


--
-- Data for Name: tarea_responsable; Type: TABLE DATA; Schema: public; Owner: mads
--

COPY public.tarea_responsable (fk_tarea, fk_usuario) FROM stdin;
10	1
11	3
12	4
13	1
16	5
17	3
18	1
20	4
21	5
41	4
42	5
43	4
48	5
49	4
50	4
12	3
61	1
61	3
61	4
62	1
63	4
64	3
65	1
66	5
67	1
67	3
68	3
69	5
70	3
70	5
\.


--
-- Data for Name: tareas; Type: TABLE DATA; Schema: public; Owner: mads
--

COPY public.tareas (id, titulo, usuario_id, descripcion, equipo_id, estado, destacada, prioridad, fecha_inicio, fecha_fin, creada_por_id, github_autor, creada_en, actualizada_en, hito_id, posicion, github_issue, github_actualizada_en, github_huella, github_pendiente, github_pendiente_usuario_id, github_item_id, github_tablero_actualizada_en, github_cerrada_por_pr, github_ajenos, recurrencia, completada_en) FROM stdin;
55	Leer un libro	1	\N	\N	TODO	f	\N	\N	\N	1	\N	2026-12-13 10:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
36	Organizar la cena del equipo	5	\N	\N	TODO	t	\N	2026-12-26	2027-01-03	5	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
40	Recuperar la contraseña	6	\N	\N	TODO	f	\N	2026-12-17	2026-12-19	6	\N	2026-12-14 10:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
2	Renovar DNI	1	Pedir cita previa en la web de la policía	\N	TODO	t	ALTA	2026-12-21	2027-01-05	1	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
3	Pedir cita con el dentista	1	\N	\N	IN_PROGRESS	f	ALTA	2026-12-13	2026-12-20	1	\N	2026-12-10 10:00:00	2026-12-13 12:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
7	Preparar el examen de MADS	3	\N	\N	IN_PROGRESS	t	ALTA	2026-12-06	2026-12-22	3	\N	2026-12-03 10:00:00	2026-12-06 12:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
23	Revisar los usuarios bloqueados	2	\N	\N	TODO	t	ALTA	2026-12-17	2026-12-18	2	\N	2026-12-14 10:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
27	Hacer la declaración de la renta	1	Plazo hasta el 30 de junio\n\n- [x] Descargar el borrador\n- [ ] Revisar las deducciones\n- [ ] Presentarla	\N	IN_PROGRESS	t	ALTA	2026-12-01	2027-01-15	1	\N	2026-11-28 10:00:00	2026-12-01 12:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
4	Pagar la matrícula	1	\N	\N	DONE	f	\N	2026-11-26	2026-12-01	1	\N	2026-11-23 10:00:00	2026-12-01 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-01 18:00:00
25	Actualizar la página Acerca de	2	\N	\N	DONE	f	\N	2026-12-10	2026-12-12	2	\N	2026-12-07 10:00:00	2026-12-12 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-12 18:00:00
29	Eliminar los equipos sin miembros	2	\N	\N	DONE	f	\N	2026-12-07	2026-12-07	2	\N	2026-12-04 10:00:00	2026-12-07 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-07 18:00:00
32	Renovar el carné de la biblioteca	3	\N	\N	DONE	f	\N	2026-12-12	2026-12-13	3	\N	2026-12-09 10:00:00	2026-12-13 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-13 18:00:00
35	Pagar el alquiler	4	\N	\N	DONE	f	\N	2026-12-10	2026-12-10	4	\N	2026-12-07 10:00:00	2026-12-10 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-10 18:00:00
39	Enviar el currículum	5	\N	\N	DONE	f	\N	2026-12-13	2026-12-14	5	\N	2026-12-10 10:00:00	2026-12-14 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-14 18:00:00
46	Hacer la compra de la semana	1	- [x] Fruta\n- [x] Leche\n- [x] Pan\n- [x] Detergente	\N	DONE	f	\N	2026-12-13	2026-12-14	1	\N	2026-12-10 10:00:00	2026-12-14 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-14 18:00:00
6	Ir al gimnasio	1	\N	\N	DONE	f	BAJA	2026-12-09	2026-12-15	1	\N	2026-12-06 10:00:00	2026-12-15 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-15 18:00:00
56	Renovar el seguro del coche	1	\N	\N	DONE	f	ALTA	2026-11-01	2026-11-06	1	\N	2026-10-29 10:00:00	2026-11-06 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-11-06 18:00:00
57	Cambiar el aceite del coche	1	\N	\N	DONE	f	MEDIA	2026-11-10	2026-11-13	1	\N	2026-11-07 10:00:00	2026-11-13 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-11-13 18:00:00
58	Contestar los correos pendientes	1	\N	\N	DONE	f	BAJA	2026-11-19	2026-11-20	1	\N	2026-11-16 10:00:00	2026-11-20 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-11-20 18:00:00
59	Ordenar el armario	1	\N	\N	DONE	f	\N	2026-11-25	2026-11-27	1	\N	2026-11-22 10:00:00	2026-11-27 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-11-27 18:00:00
60	Hacer copia de las fotos	1	\N	\N	DONE	f	MEDIA	2026-12-02	2026-12-04	1	\N	2026-11-29 10:00:00	2026-12-04 18:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-04 18:00:00
30	Entregar la práctica de MADS	3	Falta la memoria	\N	IN_PROGRESS	f	ALTA	2026-12-04	2026-12-20	3	\N	2026-12-01 10:00:00	2026-12-04 12:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
33	Preparar la presentación del TFG	4	\N	\N	IN_PROGRESS	t	ALTA	2026-11-26	2027-01-10	4	\N	2026-11-23 10:00:00	2026-11-26 12:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
44	Preparar la mudanza	1	Al piso nuevo a final de mes\n\n- [x] Pedir presupuesto a dos empresas\n- [x] Comprar cajas\n- [ ] Dar de baja la luz y el agua\n- [ ] Empaquetar la cocina\n- [ ] Cambiar la dirección en el banco	\N	IN_PROGRESS	f	ALTA	2026-12-10	2026-12-25	1	\N	2026-12-07 10:00:00	2026-12-10 12:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
5	Comprar regalo de cumpleaños	1	Para el sábado	\N	TODO	t	MEDIA	2026-12-17	2026-12-21	1	\N	2026-12-14 10:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
8	Devolver libros a la biblioteca	3	\N	\N	TODO	f	MEDIA	2026-12-17	2026-12-23	3	\N	2026-12-14 10:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
24	Preparar la copia de seguridad	2	Antes del viernes	\N	IN_PROGRESS	f	MEDIA	2026-12-15	2026-12-19	2	\N	2026-12-12 10:00:00	2026-12-15 12:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
26	Llamar al fontanero	1	\N	\N	TODO	f	MEDIA	2026-12-17	2026-12-17	1	\N	2026-12-14 10:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
31	Comprar los billetes de tren	3	\N	\N	TODO	t	MEDIA	2026-12-19	2026-12-22	3	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
37	Pedir las vacaciones	5	Del 1 al 15 de agosto	\N	IN_PROGRESS	f	MEDIA	2026-12-14	2026-12-21	5	\N	2026-12-11 10:00:00	2026-12-14 12:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
45	Organizar el viaje a Lisboa	1	- [ ] Reservar el vuelo\n- [ ] Buscar alojamiento\n- [ ] Mirar qué visitar	\N	TODO	t	MEDIA	2026-12-24	2026-12-28	1	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
47	Estudiar para el examen de inglés	3	Examen oral y escrito\n\n- [x] Repasar el vocabulario\n- [ ] Hacer dos exámenes de práctica\n- [ ] Preparar la presentación oral	\N	IN_PROGRESS	f	MEDIA	2026-12-12	2026-12-22	3	\N	2026-12-09 10:00:00	2026-12-12 12:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
1	Lavar coche	1	\N	\N	TODO	f	BAJA	2026-12-18	2026-12-19	1	\N	2026-12-15 10:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
9	Arreglar la bicicleta	4	\N	\N	TODO	f	BAJA	2026-12-19	2026-12-26	4	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
28	Revisar el registro de nuevos usuarios	2	\N	\N	TODO	f	BAJA	2026-12-18	2026-12-20	2	\N	2026-12-15 10:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
34	Apuntarse a pádel	4	\N	\N	TODO	f	BAJA	2026-12-23	2026-12-30	4	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
38	Revisar el contrato de la luz	5	\N	\N	TODO	f	BAJA	2026-12-20	2026-12-27	5	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
51	Sacar la basura	1	\N	\N	TODO	f	BAJA	2026-12-17	2026-12-17	1	\N	2026-12-14 10:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	SEMANAL	2026-12-16 08:00:00
52	Regar las plantas	1	\N	\N	TODO	f	\N	2026-12-16	2026-12-16	1	\N	2026-12-13 10:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	DIARIA	2026-12-16 08:00:00
53	Pagar la cuota del gimnasio	1	\N	\N	TODO	f	MEDIA	2027-01-02	2027-01-02	1	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	MENSUAL	2026-12-16 08:00:00
54	Devolver el paquete	1	Se pasó el plazo de devolución	\N	TODO	f	ALTA	2026-12-10	2026-12-14	1	\N	2026-12-07 10:00:00	2026-12-10 12:00:00	\N	\N	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
10	Diseñar el modelo de datos	\N	\N	1	DONE	f	\N	2026-11-25	2026-12-02	1	\N	2026-11-22 10:00:00	2026-12-02 18:00:00	1	1	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-02 18:00:00
18	Publicar la beta en la tienda	\N	\N	2	DONE	f	\N	2026-12-04	2026-12-08	1	\N	2026-12-01 10:00:00	2026-12-08 18:00:00	3	3	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-08 18:00:00
43	Publicar el anuncio en redes sociales	\N	\N	3	DONE	f	\N	2026-12-06	2026-12-09	4	\N	2026-12-03 10:00:00	2026-12-09 18:00:00	4	4	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-09 18:00:00
62	Elegir el framework	\N	\N	1	DONE	f	ALTA	2026-10-27	2026-11-01	1	\N	2026-10-24 10:00:00	2026-11-01 18:00:00	1	10	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-11-01 18:00:00
63	Montar el repositorio	\N	\N	1	DONE	f	MEDIA	2026-11-02	2026-11-08	1	\N	2026-10-30 10:00:00	2026-11-08 18:00:00	1	11	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-11-08 18:00:00
64	Diseñar el logotipo	\N	\N	1	DONE	f	BAJA	2026-11-11	2026-11-16	1	\N	2026-11-08 10:00:00	2026-11-16 18:00:00	1	12	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-11-16 18:00:00
65	Escribir el README	\N	\N	1	DONE	f	\N	2026-11-18	2026-11-22	1	\N	2026-11-15 10:00:00	2026-11-22 18:00:00	2	13	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-11-22 18:00:00
66	Configurar el proyecto de Android	\N	\N	2	DONE	f	MEDIA	2026-11-06	2026-11-11	5	\N	2026-11-03 10:00:00	2026-11-11 18:00:00	\N	7	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-11-11 18:00:00
67	Pantalla de inicio de sesión	\N	\N	2	DONE	f	ALTA	2026-11-21	2026-11-25	5	\N	2026-11-18 10:00:00	2026-11-25 18:00:00	3	8	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-11-25 18:00:00
69	Reservar la sala de la biblioteca	\N	\N	4	DONE	f	\N	2026-12-08	2026-12-11	3	\N	2026-12-05 10:00:00	2026-12-11 18:00:00	5	2	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-11 18:00:00
19	El botón de volver no responde	\N	\N	2	TODO	f	\N	2026-12-20	2026-12-23	\N	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	4	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
42	Añadir el modo oscuro	\N	\N	2	IN_PROGRESS	f	\N	2026-12-12	2026-12-26	5	\N	2026-12-09 10:00:00	2026-12-12 12:00:00	\N	5	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
14	Configurar la integración continua	\N	\N	1	TODO	f	MEDIA	2026-12-19	2026-12-24	\N	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	5	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
48	Preparar la versión 1.1	\N	- [ ] Actualizar las dependencias\n- [ ] Probar en Android\n- [ ] Probar en iOS\n- [ ] Escribir las notas de la versión	2	TODO	f	ALTA	2026-12-18	2026-12-25	5	\N	2026-12-15 10:00:00	2026-12-16 08:00:00	\N	6	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
12	Crear la API de usuarios	\N	\N	1	IN_PROGRESS	f	ALTA	2026-12-11	2026-12-25	4	\N	2026-12-08 10:00:00	2026-12-11 12:00:00	2	3	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
16	Corregir el cierre al girar la pantalla	\N	\N	2	IN_PROGRESS	t	ALTA	2026-12-14	2026-12-19	5	\N	2026-12-11 10:00:00	2026-12-14 12:00:00	3	1	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
11	Maquetar la página de inicio	\N	Seguir el prototipo de Figma\n\n- [x] Cabecera\n- [ ] Portada\n- [ ] Pie	1	IN_PROGRESS	t	MEDIA	2026-12-09	2026-12-21	3	\N	2026-12-06 10:00:00	2026-12-09 12:00:00	2	2	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
13	Añadir validación a los formularios	\N	\N	1	TODO	f	MEDIA	2026-12-22	2026-12-29	1	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	2	4	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
41	Escribir los tests de la API	\N	\N	1	TODO	f	MEDIA	2026-12-25	2027-01-01	4	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	2	7	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
49	Preparar la demo para el cliente	\N	Reunión con el cliente al acabar la primera versión\n\n- [ ] Preparar los datos de ejemplo\n- [ ] Ensayar la demo\n- [ ] Grabar un vídeo por si falla la conexión	1	TODO	f	MEDIA	2026-12-27	2026-12-29	4	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	2	8	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
17	Las notificaciones llegan duplicadas	\N	\N	2	TODO	f	MEDIA	2026-12-18	2026-12-22	3	\N	2026-12-15 10:00:00	2026-12-16 08:00:00	3	2	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
15	Revisar la accesibilidad	\N	\N	1	TODO	f	BAJA	2026-12-26	2027-01-05	\N	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	6	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
50	Planificar las publicaciones de diciembre	\N	- [x] Calendario de publicaciones\n- [x] Textos de la primera semana\n- [ ] Imágenes\n- [ ] Programar en las redes	3	IN_PROGRESS	f	BAJA	2026-12-13	2026-12-22	4	\N	2026-12-10 10:00:00	2026-12-13 12:00:00	\N	5	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
20	Preparar la campaña de lanzamiento	\N	\N	3	IN_PROGRESS	f	ALTA	2026-12-02	2026-12-30	4	\N	2026-11-29 10:00:00	2026-12-02 12:00:00	4	1	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
21	Escribir la nota de prensa	\N	\N	3	TODO	f	MEDIA	2026-12-23	2026-12-26	5	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	4	2	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
22	Diseñar los carteles	\N	\N	3	TODO	f	BAJA	2026-12-21	2026-12-28	\N	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	4	3	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
61	Reunión semanal del equipo	\N	Revisar el tablero y repartir las tareas de la semana	1	TODO	f	MEDIA	2026-12-19	2026-12-19	1	\N	2026-12-16 08:00:00	2026-12-16 08:00:00	\N	9	\N	\N	\N	f	\N	\N	\N	\N	\N	SEMANAL	2026-12-16 08:00:00
68	Elegir el libro de enero	\N	Propuestas:\n\n- [ ] Una novela\n- [ ] Un ensayo	4	TODO	t	MEDIA	2026-12-18	2026-12-25	3	\N	2026-12-15 10:00:00	2026-12-16 08:00:00	5	1	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
70	Resumir el libro de diciembre	\N	\N	4	IN_PROGRESS	f	BAJA	2026-12-12	2026-12-20	3	\N	2026-12-09 10:00:00	2026-12-12 12:00:00	\N	3	\N	\N	\N	f	\N	\N	\N	\N	\N	\N	2026-12-16 08:00:00
\.


--
-- Data for Name: usuarios; Type: TABLE DATA; Schema: public; Owner: mads
--

COPY public.usuarios (id, admin, bloqueado, email, fecha_nacimiento, nombre, password, github_login, github_token, github_refresh_token, github_token_caduca, github_refresh_caduca) FROM stdin;
1	f	f	user@ua	2001-03-15	Carlos Sánchez	123	\N	\N	\N	\N	\N
2	t	f	admin@ua	\N	Administrador	admin	\N	\N	\N	\N	\N
3	f	f	ana@ua	2002-07-22	Ana García	123	\N	\N	\N	\N	\N
4	f	f	luis@ua	2000-11-05	Luis Pérez	123	\N	\N	\N	\N	\N
5	f	f	marta@ua	\N	Marta López	123	\N	\N	\N	\N	\N
6	f	t	bloqueado@ua	\N	Pepe Bloqueado	123	\N	\N	\N	\N	\N
\.


--
-- Name: categorias_id_seq; Type: SEQUENCE SET; Schema: public; Owner: mads
--

SELECT pg_catalog.setval('public.categorias_id_seq', 13, true);


--
-- Name: equipos_id_seq; Type: SEQUENCE SET; Schema: public; Owner: mads
--

SELECT pg_catalog.setval('public.equipos_id_seq', 4, true);


--
-- Name: hitos_id_seq; Type: SEQUENCE SET; Schema: public; Owner: mads
--

SELECT pg_catalog.setval('public.hitos_id_seq', 5, true);


--
-- Name: roles_equipo_id_seq; Type: SEQUENCE SET; Schema: public; Owner: mads
--

SELECT pg_catalog.setval('public.roles_equipo_id_seq', 7, true);


--
-- Name: solicitudes_equipo_id_seq; Type: SEQUENCE SET; Schema: public; Owner: mads
--

SELECT pg_catalog.setval('public.solicitudes_equipo_id_seq', 3, true);


--
-- Name: tareas_id_seq; Type: SEQUENCE SET; Schema: public; Owner: mads
--

SELECT pg_catalog.setval('public.tareas_id_seq', 70, true);


--
-- Name: usuarios_id_seq; Type: SEQUENCE SET; Schema: public; Owner: mads
--

SELECT pg_catalog.setval('public.usuarios_id_seq', 6, true);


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

\unrestrict VwUIRXfL7VJ8kIRiznGLlO3eiEwGK9uMAyylVyPAVV6Au0RXm3qC6HTaXdpjDWU

