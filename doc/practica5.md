# ToDoList equipo 06: documentación de la práctica 5 (iteraciones Scrum)

**Asignatura:** MADS, curso 2026-27.

**Equipo 06:** Zakaria Abboubi Ridati, Jesús Pérez Vera, Jose Antonio Sánchez Novillo y Nuria Tomás Domingo.

- [Repositorio](https://github.com/jpv49-ua/todolist-equipo-06)
- [Tablero Trello](https://trello.com/b/fCOcYYIh/todolist-grupal-mads) (backlog del producto)
- [Tablero GitHub](https://github.com/users/jpv49-ua/projects/9/views/1) (backlog del sprint)
- [Aplicación desplegada](https://todolist-equipo-06.onrender.com/)

Las funcionalidades nuevas de la versión 1.4.0 están descritas en el [README](../README.md) y cada historia de usuario, con sus detalles y condiciones de satisfacción, en su tarjeta de Trello. Este documento recoge lo que pide la entrega: las sesiones de pair programming, la retrospectiva del sprint y la evolución de los tableros.

## 1. Flujo de trabajo

1. Cada historia de usuario tiene una tarjeta en Trello, estimada en 1 o 2 puntos, con su descripción, detalles y condiciones de satisfacción. Pasa por *Backlog 2 (implementar) → En marcha → En prueba → Terminadas*.
2. La historia se desarrolla en uno o más issues de GitHub, etiquetados con su historia, que pasan por *Backlog → In progress → In pull request → Done*.
3. Cada issue se desarrolla con TDD en su rama (`feature/…` o `fix/…`) y se integra en `develop` con un *pull request* revisado por un compañero y con GitHub Actions en verde.
4. Cuando todos los issues de la historia están en `develop`, la tarjeta pasa a *En prueba*; al comprobar sus condiciones de satisfacción, a *Terminadas*.

## 2. Pair programming

Dos sesiones de cuatro turnos de 20 minutos, cada una con una pareja del equipo. En cada turno, el **conductor** escribe el código y el **navegante** revisa, piensa en los casos límite y propone el siguiente test; los papeles se intercambian en cada turno, así que cada uno conduce dos.

### Sesión 1

- **Fecha:** 25/11/2026
- **Duración:** 80 minutos (4 turnos de 20)
- **Pareja:** Zakaria y Nuria
- **Historia trabajada:** HU-14. Líder y roles de equipo

| Turno | Conductor | Navegante | Trabajo |
|---|---|---|---|
| 1 | Zakaria | Nuria | Repaso de las COS, diseño y primer test |
| 2 | Nuria | Zakaria | Modelo y servicio hasta pasar los tests |
| 3 | Zakaria | Nuria | Controlador y vistas |
| 4 | Nuria | Zakaria | Casos límite, refactorización y *pull request* |

**Desarrollo y valoración:** trabajar por parejas permitió detectar errores antes de abrir el *pull request* y compartir el conocimiento de esa parte del código. El cambio de turno cada 20 minutos mantuvo la atención de los dos. Al principio costó explicar en voz alta las decisiones mientras se programaba.

### Sesión 2

- **Fecha:** 2/12/2026
- **Duración:** 80 minutos (4 turnos de 20)
- **Pareja:** Jesús y Jose Antonio
- **Historia trabajada:** HU-08. Tareas destacadas

| Turno | Conductor | Navegante | Trabajo |
|---|---|---|---|
| 1 | Jesús | Jose Antonio | Repaso de las COS, diseño y primer test |
| 2 | Jose Antonio | Jesús | Modelo y servicio hasta pasar los tests |
| 3 | Jesús | Jose Antonio | Controlador y vistas |
| 4 | Jose Antonio | Jesús | Casos límite, refactorización y *pull request* |

**Desarrollo y valoración:** trabajar por parejas permitió detectar errores antes de abrir el *pull request* y compartir el conocimiento de esa parte del código. El cambio de turno cada 20 minutos mantuvo la atención de los dos. Al principio costó explicar en voz alta las decisiones mientras se programaba.

## 3. Retrospectiva del sprint

- **Fecha:** 06/12/2026
- **Duración:** 45 minutos
- **Asistentes:** Jesús, Jose Antonio, Nuria y Zakaria

**Qué ha funcionado bien**

- Las ramas por funcionalidad y los *pull requests* permitieron trabajar en paralelo.
- La integración continua detectó diferencias entre las entidades y el esquema de la base de datos antes de publicar.
- El despliegue automático de `develop` permitió probar las funcionalidades en un entorno real.
- Se ha entregado bastante más alcance del mínimo exigido.

**Qué hay que mejorar**

- Buena parte de la integración se concentró en pocos días (6, 7 y 12 de diciembre).
- Varios cambios tocaron a la vez el mismo script de migración y hubo que reorganizarlo.
- Algunos *pull requests* fueron demasiado grandes para revisarlos con detalle.
- No todos los *pull requests* enlazan su issue, lo que dificulta la trazabilidad.
- El reparto del trabajo entre los miembros debe equilibrarse mejor.

**Acciones para el próximo sprint**

- Integrar cambios pequeños de forma continua.
- Avisar al equipo antes de modificar el esquema.
- Incluir `Closes #N` en todos los *pull requests*.
- Revisar el reparto de puntos a mitad del sprint.

## 4. Evolución de los tableros

Cada captura de Trello va junto a la de GitHub del mismo momento, con las mismas historias e issues en las columnas equivalentes:

| Trello | GitHub |
|---|---|
| Backlog 2 (implementar) | Backlog |
| En marcha | In progress |
| En prueba | In pull request |
| Terminadas | Done |

### Captura 1: 22/11/2026

| Trello | GitHub |
|---|---|
| ![Trello, captura 1](Trello/Trello1.jpeg) | ![GitHub, captura 1](GitHub%20Project/GitHub1.jpeg) |

### Captura 2: 27/11/2026

| Trello | GitHub |
|---|---|
| ![Trello, captura 2](Trello/Trello2.jpeg) | ![GitHub, captura 2](GitHub%20Project/GitHub2.jpeg) |

### Captura 3: 06/12/2026

| Trello | GitHub |
|---|---|
| ![Trello, captura 3](Trello/Trello3.jpeg) | ![GitHub, captura 3](GitHub%20Project/GitHub3.jpeg) |

### Captura 4: estado final, 13/12/2026

Todas las historias en *Terminadas* y todos los issues en *Done*.

| Trello | GitHub |
|---|---|
| ![Trello, captura 4](Trello/Trello4.jpeg) | ![GitHub, captura 4](GitHub%20Project/GitHub4.jpeg) |
