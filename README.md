# ToDoList

Aplicación ToDoList de la asignatura [MADS](https://cvnet.cpd.ua.es/Guia-Docente/GuiaDocente/Index?wlengua=es&wcodasi=34037&scaca=2026-27) desarrollada con Spring Boot y plantillas Thymeleaf.

Versión actual: **1.4.0-SNAPSHOT**

## Funcionalidades

- Registro, login y logout de usuarios.
- Inicio de sesión con GitHub y con Google (Gmail), además de con email y contraseña. Los botones solo salen si se han configurado las claves de cada proveedor; ver [Iniciar sesión con GitHub y Google](#iniciar-sesión-con-github-y-google).
- Gestión de tareas propias: listar, crear, editar y borrar.
- Menú común: en escritorio es una columna fija a la izquierda con enlaces a *Hoy*, las tareas, las estadísticas, las destacadas, los equipos, las categorías y (solo el administrador) los usuarios, más el botón de modo claro/oscuro y el desplegable del usuario al pie; el enlace de la sección actual aparece marcado. En móvil se convierte en una barra superior (logo, tema y usuario) y una barra de pestañas fija abajo con Hoy, Tareas, un botón + para crear una tarea, Equipos y Cuenta (*Mis categorías* está en el desplegable del usuario). El logo enlaza a la página "acerca de".
- Perfil y base de datos: la página "acerca de" (`/about`) muestra el perfil activo y la base de datos a la que está conectada la aplicación (motor, host y nombre; nunca el usuario ni la contraseña). Fuera de producción, una etiqueta bajo el logo, en el menú, el login y el registro, lo resume, p.ej. «dev · H2» o «postgres · PostgreSQL». Con el perfil `postgres-prod` la etiqueta no aparece. Los datos los da el bean `EntornoInfo` (`config/EntornoInfo.java`).
- Versión de la aplicación: el login y la página "acerca de" muestran la versión del `pom.xml` (p.ej. «Versión 1.4.0-SNAPSHOT»). Maven la copia al compilar en `app.version=@project.version@` de `application.properties` (también en el de los tests, cuyo filtrado se activa en el `pom.xml`) y la plantilla la lee con `${@entornoInfo.version}`, así que al cambiar la `<version>` del pom no hay que tocar ninguna página.
- Aspecto: Bootstrap 5.3 personalizado en `app.css` (acento verde azulado, botones redondeados, fuentes Inter y Space Grotesk servidas por la propia aplicación). En móvil y en pantallas medianas (por debajo de 1200 px, donde las siete columnas no caben), las tareas del listado se muestran como tarjetas.
- Usuario administrador: se puede marcar al registrarse, pero solo puede existir uno.
- Listado de usuarios registrados (`/registrados`) y descripción de cada usuario (`/registrados/{id}`), accesibles solo para el administrador.
- Bloqueo y habilitación de usuarios por parte del administrador. Un usuario bloqueado no puede hacer login.
- Tras registrarse, el usuario entra directamente en la aplicación sin tener que hacer login.
- Página de cuenta (`/cuenta`) con los datos del usuario logeado, accesible desde el desplegable del usuario.
- Edición del perfil (`/cuenta/editar`): desde su página de cuenta, cada usuario puede modificar su email, su nombre y su fecha de nacimiento. No se puede dejar el email vacío ni usar uno que ya pertenezca a otro usuario; la contraseña y los atributos `admin` y `bloqueado` no se modifican.
- Cambio de contraseña (`/cuenta/contrasena`): desde su página de cuenta, cada usuario puede cambiar su contraseña indicando la actual y escribiendo dos veces la nueva. Quien entró con GitHub o Google y aún no tiene contraseña ve *Crear contraseña*, que no pide la actual. La actual tiene que ser correcta, la nueva no puede estar vacía ni ser igual a la actual, y las dos nuevas tienen que coincidir. Los campos del formulario nunca vienen rellenos. El resto de datos del usuario no se modifica.
- Descripción de las tareas (hasta la 1.3.0 era el *comentario*): cada tarea puede tener una descripción en Markdown y sin límite de longitud, como el cuerpo de una issue de GitHub. Se escribe al crear y al editar la tarea, personal o de equipo, y también en la página de detalle `/tareas/{id}`. Esa página es de solo lectura, como la de las tareas de equipo: muestra el estado, la prioridad, las fechas, las categorías, la autoría y la descripción convertida a HTML (el HTML que traiga el texto se muestra como texto, no entra en la página), con los botones *Editar*, *Duplicar* y *Volver*. La descripción solo se edita al pulsar *Editar descripción* (o *Añadir descripción*), que abre `?editar=descripcion` con el formulario en su lugar y *Cancelar* para volver a leerla. En el listado, el nombre de cada tarea abre ese detalle, sin editar (como las tarjetas de los equipos), y la columna *Descripción* muestra solo su primera línea, sin las marcas de Markdown: al pincharla también se abre el detalle. El lápiz y *+ añadir descripción* van directamente a editarla, y la papelera la borra. Encima de cada campo de descripción (tareas personales y de equipo, la página de la tarea y los hitos) hay dos pestañas, *Escribir* y *Vista previa*, como en GitHub. La vista previa envía el texto a `POST /markdown/vista-previa` (`MarkdownController`, solo con sesión iniciada y como mucho 10000 caracteres). Esa ruta devuelve el HTML de `Markdown.html`, el mismo que se usa para la descripción guardada, que escapa el HTML que venga en el texto. Las pestañas las monta `interfaz.js` sobre los `textarea` con `data-vista-previa`. Se cambia de una a otra con las flechas, y al volver a *Escribir* el foco vuelve al campo.
- Subtareas: como en las issues de GitHub, las líneas `- [ ] paso` y `- [x] paso` de la descripción son una lista de comprobación. En el detalle de la tarea, personal o de equipo, salen como casillas que se marcan con un clic, sin abrir el formulario (`subtareas.js` las guarda con `fetch` y, si falla, la casilla vuelve a como estaba), con una barra de progreso encima («1 de 3 subtareas hechas»). *Mis tareas*, *Estados* y *Reparto* muestran el contador «1/3», en verde cuando están todas. No hay tabla nueva: se guardan en la propia descripción, así que en un equipo conectado se sincronizan con el cuerpo de la issue. `Markdown.progreso` las cuenta y `Markdown.marca` cambia la casilla número *n*, saltándose las que están dentro de un bloque de código (```); `htmlEditable` pinta las casillas numeradas (`data-indice`) y `html`, de solo lectura. En los datos de prueba tienen subtareas *Hacer la declaración de la renta* y *Maquetar la página de inicio*.
- Cambiar el título en la lista: en *Mis tareas* (lápiz junto al título, que aparece al pasar el ratón y en el móvil se ve siempre) y en las tarjetas de *Estados* y *Reparto* (opción *Cambiar título* del menú «…») el título pasa a ser un campo, sin abrir el formulario *Editar*. También con <kbd>F2</kbd> teniendo el foco en el título. Enter o salir del campo guarda y Esc lo deja como estaba; si el título queda vacío o pasa de 255 caracteres, el campo sigue abierto con el motivo debajo. Al guardar sale un aviso con *Deshacer* (`tituloEnLinea.js`, con `fetch`), que no se cierra mientras se tiene el ratón o el foco encima. Mientras se escribe, la tarjeta no se arrastra. En un equipo conectado, el título nuevo llega a la issue como cualquier otra edición. `TareaService.cambiaTitulo` cambia solo el título (los responsables no se tocan).
- Estado *Descartada*: además de *Por hacer*, *En progreso* y *Hecha*, una tarea se puede marcar como *Descartada* cuando ya no se va a hacer (en GitHub, una issue cerrada como *not planned*). No se borra: se oculta como las hechas, sale tachada con la casilla *Mostrar completadas y descartadas* o con el filtro de estado, y no aparece en el reparto del equipo.
- Autoría de las tareas: cada tarea guarda quién la creó (en una tarea de equipo, quien la crea, aunque sea para otro) y cuándo, y cuándo se cambió por última vez. La página de la tarea lo muestra como GitHub: «Creada por Ana García hace 3 días · editada hace 5 min». El listado de tareas y el detalle del equipo se pueden ordenar por *Más recientes*; el orden elegido se recuerda mientras dura la sesión.
- Equipos: cualquier usuario puede crear equipos, ver sus miembros y unirse o salir de ellos. La lista de equipos tiene un buscador por nombre y el interruptor *Solo mis equipos*. El administrador puede además cambiar el nombre de un equipo y eliminarlo. Si el equipo tiene tareas, antes de eliminarlo se muestra un aviso con sus tareas y se puede elegir entre eliminar el equipo junto con sus tareas o cancelar.
- Tareas de equipo: los miembros de un equipo ven sus tareas en las pestañas *Estados*, *Reparto* y *Cronograma*. La pestaña *Miembros* (`/equipos/{id}`) solo trata de las personas: sus roles, las solicitudes y las acciones del líder, y de cada miembro cuántas tareas tiene pendientes («3 tareas pendientes» o «Sin tareas pendientes»), con un enlace a su columna del *Reparto* (`/equipos/{id}/reparto#miembro-{idUsuario}`). En *Estados* están *+ Nueva tarea*, el cambio a *Calendario* y, en el menú de cada tarjeta, *Subir a GitHub* y *Borrar* (con *Deshacer*). Crear o editar una tarea sin `volver` acaba en *Estados*. Una tarea de equipo puede tener varios responsables, como una issue de GitHub varios *assignees*: se marcan con una casilla por miembro en los formularios (ninguna, sin asignar), y una tarea compartida sale en cada uno de ellos con «con …» y los nombres de los demás. Cualquier miembro puede crear, editar y borrar tareas del equipo, cambiar sus responsables y apuntarse a una tarea sin asignar, que lo añade sin quitar a nadie. Quien sale del equipo o es expulsado deja de ser responsable de sus tareas, que siguen en el equipo.
- Asignadas a mí en equipos: *Mis tareas* muestra encima de la tabla, en una sección plegable, las tareas pendientes (ni hechas ni descartadas) de tus equipos de las que eres responsable. Están ordenadas por fecha de fin (las que no tienen, al final) y no les afectan los filtros del listado personal. Cada una lleva el nombre de su equipo (enlace a su *Estados*), el título (enlace para editarla, que vuelve a *Mis tareas*), la prioridad, el estado y las fechas. En el móvil, esos detalles pasan a la línea de abajo. Si no tienes ninguna, la sección no sale. La consulta es `TareaService.tareasDeEquipoAsignadas`.
- Acciones en lote en *Mis tareas*: cada tarea tiene una casilla, y la cabecera de la tabla una para marcarlas todas. Al marcar alguna aparece abajo una barra con cuántas hay, *Marcar hechas*, *Destacar*, *Borrar* y el menú *Más*, que tiene la prioridad (o *Sin prioridad*), *Añadir categoría* (se suma a las que ya tengan), *Quitar estrella* y *Seleccionar todas*. La X de la barra o Esc quitan la selección. Todo va a `POST /usuarios/{id}/tareas/lote` (`ids`, `accion` y, para la prioridad y la categoría, `valor`), que vuelve al listado con los mismos filtros. Si alguna tarea no es una tarea personal del usuario o ya no existe (por ejemplo, porque se borró en otra pestaña), no cambia ninguna y vuelve al listado con un error que lo explica, sin dar ningún dato de las tareas ajenas. `TareaService.aplicaLote` lo hace todo en una sola transacción. El borrado en lote no pide confirmación, igual que el de una sola tarea. El aviso dice «3 tareas borradas», y *Deshacer* (o Ctrl+Z / ⌘+Z) las recupera todas de una vez. Las demás acciones en lote también se deshacen igual: el aviso dice lo que se hizo («3 tareas destacadas») con su *Deshacer*, que solo vuelve atrás lo que cambió esa acción (la estrella, la prioridad, el estado o la categoría añadida, solo donde no estaba), sin pisar lo que se haya cambiado después. Al deshacer *Marcar hechas* en una tarea recurrente, vuelve a su estado y a ser recurrente, y se borra la repetición que se creó al completarla. Para eso `PapeleraTareas` es una pila de `CambioLote` (la acción, su valor, una copia de cada tarea de antes y las repeticiones creadas): un borrado suelto es un lote de una tarea, y Deshacer quita siempre lo último que se hizo (`TareaService.deshaceCambioLote` para las acciones, `restauraTarea` para los borrados). El atajo Ctrl+Z solo se deja al navegador en los campos donde se escribe, no en las casillas ni en los desplegables. En el móvil, la barra queda encima de la barra de pestañas de abajo y pasa a dos filas si no cabe.
- Detalle de una tarea de equipo (`/equipos/{id}/tareas/{idTarea}`): una página de solo lectura, igual que la de las tareas personales. Muestra las migas, el título con su issue de GitHub y la estrella, la autoría, el estado, los responsables, la prioridad, las fechas, el hito, las categorías y la descripción en Markdown. Tiene los botones *Editar* y *Duplicar*, y *Volver* a la vista desde la que se abrió. Es lo que abren el título de las tarjetas de *Estados*, *Reparto* y *Cronograma*, el calendario y *Asignadas a mí*. Para ir directamente al formulario, el menú «…» de cada tarjeta tiene *Editar*. Solo para miembros (401) y para tareas de ese equipo (404). El calendario personal también abre ahora el detalle (`/tareas/{id}`) en lugar del formulario. En el móvil, los datos pasan a una sola columna, cada nombre encima de su valor.
- Duplicar tarea: en *Mis tareas* (icono de copiar, junto a *Editar*) y en el menú de cada tarjeta de *Estados*, *Duplicar* abre *Nueva tarea* (`?copiar={idTarea}`) rellena con los datos de esa tarea y el título «Copia de …». Se copian la descripción, la prioridad, las categorías, las fechas y la recurrencia y, en una tarea de equipo, también los responsables y el hito. No se copian el estado, la estrella, la autoría ni nada de GitHub. Al guardar se crea como una tarea nueva y la original no cambia. Solo se puede copiar una tarea personal propia o una del mismo equipo; si no, se responde con 404.
- Reparto de tareas del equipo: el detalle del equipo tiene las pestañas *Miembros*, *Estados*, *Reparto* (`/equipos/{id}/reparto`), *Cronograma* e *Hitos*. El reparto es un tablero con una columna por miembro (primero el usuario logeado) y otra de *Sin asignar*, que en escritorio queda fija a la izquierda. Las columnas tienen siempre el mismo ancho y, si no caben, el tablero se desliza en horizontal. Una tarea compartida sale en la columna de cada responsable, con las iniciales de todos en la tarjeta, y cuenta en cada una. Una tarea se reasigna de tres formas: arrastrándola a otra columna (cerca del borde derecho el tablero se desplaza solo), soltándola en un avatar de la tira de miembros de arriba (así se llega a cualquiera sin desplazar el tablero) o con el menú *Mover a…* de la tarjeta, que es el que se usa en el móvil y con el teclado. Mover cambia solo al responsable de la columna de origen y deja a los demás (a *Sin asignar*, solo lo quita a él); si el de destino ya era responsable, no cambia nada y lo avisa. El mismo menú tiene *Añadir a…* y *Quitar a…*, para tener más de un responsable. Después de cada cambio aparece un aviso con *Deshacer*, que vuelve a poner los responsables de antes. Los avatares llevan dos iniciales (nombre y último apellido, o las dos primeras letras del email) y un color fijo que sale del id del usuario, así que dos miembros con las mismas iniciales se distinguen por el color; al pasar el ratón o arrastrar encima se ve el nombre completo, y en el móvil el nombre de pila va debajo. Se puede filtrar por categoría, por destacadas y mostrar solo los miembros con tareas. Como en *Estados*, al pinchar el título de una tarjeta se abre la edición de la tarea, y al guardar se vuelve al reparto.
  - Las tarjetas del reparto muestran lo mismo que cada fila de *Mis tareas*: el estado (un icono; las hechas, tachadas), la prioridad, las fechas y la estrella para destacarlas. Su menú «…» tiene *Editar*, *Duplicar* y *Borrar*, con el aviso para deshacer el borrado. La estrella de Estados y Reparto envía `volver` a `POST /equipos/{id}/tareas/{idTarea}/destacada` para volver a esa vista.
- Contadores en las pestañas del equipo: *Miembros* lleva el número de miembros, *Estados* el de tareas pendientes (ni hechas ni descartadas) e *Hitos* el de hitos abiertos (sin número si no hay ninguno), como los contadores de GitHub. Al líder, *Miembros* le muestra además un punto de aviso si hay solicitudes para entrar en el equipo. Los calcula el bean `ContadoresEquipo` (`@contadoresEquipo` en `fragments :: pestanasEquipo`), así que ninguna vista tiene que pasarlos en su modelo. Cada número lleva un texto oculto para lectores de pantalla («2 tareas pendientes»). En el móvil, si las pestañas no caben, se desplazan en horizontal dentro de su franja sin ensanchar la página. La tabla de *Miembros* pasa a tarjetas (`tabla-miembros`), con el email, las tareas pendientes y las acciones del líder uno debajo de otro.
- Estado de las tareas: cada tarea tiene un estado (`TODO`, `IN_PROGRESS` o `DONE`, que se muestran como *Por hacer*, *En progreso* y *Hecha*). En las tareas personales se cambia con un selector en la columna *Estado* del listado. En las tareas de equipo el selector está junto a cada tarea en el detalle del equipo (`/equipos/{id}`), tanto en las de cada miembro como en las sin asignar, y lo puede cambiar cualquier miembro del equipo, aunque no sea el responsable de la tarea. Al cambiarlo se vuelve al detalle con los mismos filtros (categoría, destacadas y completadas), así que una tarea que pasa a *Hecha* desaparece del listado salvo que esté marcado *Mostrar completadas*.
- Estados del equipo (como GitHub Projects): la pestaña *Estados* (`/equipos/{id}/estados`) es un kanban con una columna por estado (*Por hacer*, *En progreso* y *Hecha*; *Descartada* solo con la casilla *Mostrar descartadas*). Cada tarjeta muestra el título (que lleva al detalle de la tarea), la estrella para destacarla o quitarla (como en *Mis tareas*), la primera línea de la descripción (también lleva al detalle), la prioridad, las fechas, el hito, las categorías y las iniciales de todos sus responsables. Con la caja *Buscar tareas…* se filtra por un texto del título o de la descripción, sin distinguir mayúsculas ni tildes, y la búsqueda se recuerda con el resto de filtros. Arrastrar una tarjeta a otra columna cambia su estado, igual que el menú *Mover a…* de la tarjeta (para el teclado y el móvil). Las tarjetas tienen un orden, el mismo en el tablero, el reparto y el detalle del equipo (salvo con *Más recientes*): una tarjeta se suelta en el sitio que marca una línea, de su columna o de otra, y el menú tiene *Subir* y *Bajar*; las tareas nuevas van al final. Después de cada cambio sale un aviso con *Deshacer*, que la vuelve a poner en su estado y en su sitio. Se puede filtrar por responsable, categoría, hito y destacadas, y los filtros se conservan al mover. Lo pueden usar todos los miembros. El líder puede poner al editar el equipo un límite de tareas en progreso (como el de una columna del tablero de GitHub): la columna *En progreso* muestra entonces «3 / 2» (todas las del equipo y el límite) y se marca si lo supera, y al pasar una tarea a *En progreso*, desde el tablero o desde el detalle del equipo, sale el aviso «El equipo ya tiene 3 tareas en progreso (límite 2)». No impide nada.
- Filtros recordados en Estados: los filtros de *Estados* (responsable, categoría, hito, destacadas, vencidas y descartadas) se guardan en la sesión para cada equipo. Al volver a la pestaña sin filtros en la URL (desde otra pestaña, el menú o al guardar una tarea) se redirige con los últimos que se pusieron. Con algún filtro activo sale el chip *Quitar filtros* (`?quitar=true`), que los quita y los olvida. Si se envía el formulario sin ninguno, también se olvidan. Los de un equipo no afectan a otro.
- Filtros recordados en *Mis tareas*: igual que en *Estados*, los filtros de *Mis tareas* (categoría, estado, *Solo destacadas*, *Solo vencidas*, *Mostrar completadas y descartadas* y la búsqueda) se guardan en la sesión, en el atributo `filtrosMisTareas`, una query. Al volver a `/usuarios/{id}/tareas` sin filtros en la URL (desde el menú, otra página o tras guardar una tarea) se redirige con los últimos que se pusieron. El orden no cuenta, porque `OrdenTareas` lo recuerda aparte. El chip *Quitar filtros* (`?quitar=true`) los olvida, y lo mismo pasa al dejar el formulario con todo vacío. En el móvil ese chip va el primero de la fila, en *Mis tareas* y en *Estados*, para que se vea sin desplazarla. *Destacadas* del menú (`?destacadas=true&vista=destacadas`) es una vista aparte: no guarda ni olvida los filtros recordados, y solo en ella el menú marca *Destacadas*. Al filtrar por destacadas con el chip, sigue marcado *Tareas*. Cuando *Mis tareas* o *Estados* redirigen para poner los filtros recordados, `FlashReenvio` vuelve a enviar los atributos flash de la petición anterior, así no se pierde el aviso («Tarea creada correctamente», «Tarea borrada» con *Deshacer*…).
- Cronograma del equipo (como la vista *Roadmap* de GitHub Projects): la pestaña *Cronograma* (`/equipos/{id}/cronograma`) muestra ocho semanas, un día por columna, con una barra por tarea desde su fecha de inicio hasta la de fin (con una sola fecha, ese día) y las iniciales de sus responsables. Una línea roja marca hoy y una discontinua la fecha límite de cada hito. Las tareas no hechas cuyo fin ya pasó salen en rojo, las hechas en gris, y las que no tienen fechas en una lista aparte, *Sin fechas*. Por defecto empieza el lunes de hace dos semanas; *‹ Anterior* y *Siguiente ›* se mueven cuatro semanas, y *Hoy* vuelve. Se puede agrupar por responsable (una tarea compartida sale con cada uno) o por hito, y tiene los mismos filtros que el tablero. Es solo para ver: las fechas se cambian en el formulario de la tarea.
- Vincular GitHub para sincronizar: con la sincronización configurada (`APP_CLAVE_CIFRADO` y el login con GitHub), la página *Cuenta* tiene *Vincular GitHub*. Pide a GitHub, aparte del login, permiso para escribir en los repositorios públicos y en los tableros (`public_repo` y `project`), para que lo que cada uno cambie en un equipo conectado salga en GitHub a su nombre. Solo se acepta la cuenta de GitHub del usuario; si aún no tenía, se le une esa. El token se guarda cifrado con AES-GCM y se renueva solo cuando caduca; *Desvincular GitHub* lo borra.
- Cuenta conectada con GitHub en el menú: con la cuenta vinculada, el pie del panel izquierdo muestra el logo de GitHub, «Conectado con GitHub», la cuenta (@usuario) y un punto verde. En el móvil, donde el panel es la barra de arriba, el aviso va en el menú de usuario. Los dos llevan a *Cuenta*, donde se puede desvincular. Lo decide el bean `EstadoGitHub` (`@estadoGitHub` en las plantillas) con `TokensGitHub.estaVinculado`, lo mismo que usa *Cuenta*; sin la sincronización configurada no sale.
- Equipos conectados a GitHub: cualquier miembro con su GitHub vinculado puede conectar el equipo, desde su pestaña *GitHub*, a un repositorio público en el que tenga permiso de escritura (cada repositorio, en un solo equipo). Sus tareas se sincronizan con las issues en los dos sentidos; ver [Equipos conectados a GitHub](#equipos-conectados-a-github).
- Hitos del equipo (como los *milestones* de GitHub): la pestaña *Hitos* (`/equipos/{id}/hitos`) lista los hitos del equipo, primero los abiertos y por fecha límite, cada uno con una barra de progreso («3 de 8 hechas»; las descartadas no cuentan), su fecha límite y, si está abierto con la fecha pasada y tareas sin hacer, la marca *Con retraso*. Cualquier miembro puede crear un hito (nombre, fecha límite y descripción en Markdown, opcionales), editarlo, cerrarlo o reabrirlo y borrarlo; al borrarlo sus tareas no se borran, se quedan sin hito. Cada tarea de equipo puede estar en un hito como máximo, que se elige en un desplegable de sus formularios (solo los abiertos, más el suyo si ya está cerrado). El detalle del equipo y el reparto muestran el hito de cada tarea con una banderita y tienen un desplegable *Todos los hitos* que filtra por él y se combina con los demás filtros; el nombre de cada hito en su pestaña lleva al detalle filtrado por él.
- Categorías de las tareas: cada usuario crea sus propias categorías en *Mis categorías* (`/usuarios/{id}/categorias`), y cada equipo las suyas en `/equipos/{id}/categorias`, que puede gestionar cualquier miembro. Cada categoría tiene un color, que se elige al crearla en un desplegable que se abre hacia abajo con las muestras de una paleta predefinida, una debajo de otra (por defecto, gris); el botón del desplegable muestra el color elegido. Al crear o editar una tarea se le pueden asignar varias categorías de su propietario, con una casilla por categoría (como las labels de una issue de GitHub). El listado de tareas tiene una columna *Categoría*, que muestra todas sus categorías con su color, y un desplegable (*Todas las categorías* o una de ellas) que filtra en cuanto se elige y muestra el color de la categoría elegida; el desplegable encuentra una tarea por cualquiera de sus categorías. El detalle del equipo y el reparto muestran las categorías de cada tarea, y el detalle tiene el mismo desplegable. Al borrar una categoría sus tareas no se borran: solo se quedan sin ella.
- Tareas destacadas: junto al título de cada tarea hay una estrella, como en Gmail, que al pulsarla marca la tarea como destacada (estrella amarilla y rellena) o le quita la marca. Está en el listado de tareas personales y en el detalle del equipo, tanto en las tareas de cada miembro como en las sin asignar. En las tareas de equipo la estrella es de la tarea, así que todos los miembros la ven igual. Los dos listados tienen un chip *Solo destacadas*, que se combina con el desplegable de categoría, y al pulsar una estrella se vuelve al listado con los mismos filtros.
- Prioridad de las tareas: cada tarea tiene una prioridad (*Baja*, *Media* o *Alta*) o ninguna (*Sin prioridad*, como una issue de GitHub sin prioridad), que se elige en un desplegable al crearla y al editarla, tanto si es personal como de equipo. Una tarea nueva empieza con *Sin prioridad*, y las que ya existían antes de añadir la prioridad también quedan sin ella. Una tarea sin prioridad no muestra etiqueta. El listado de tareas personales tiene una columna *Prioridad*, entre *Categoría* y *Comentario*, que la muestra en una etiqueta con su color (verde, naranja o rojo); el detalle del equipo muestra la misma etiqueta junto a cada tarea, tanto en las de cada miembro como en las sin asignar.
- Filtro por estado: el listado de tareas personales tiene un desplegable con forma de chip (*Todos los estados*, *Por hacer*, *En progreso* o *Hecha*) que filtra en cuanto se elige, junto al de categoría. En el equipo afecta tanto a las tareas de cada miembro como a las sin asignar. Se combina con la categoría y con *Solo destacadas*. Al elegir un estado deja de importar *Mostrar completadas*: con *Hecha* se ven las tareas hechas aunque la casilla esté desmarcada. El filtro se mantiene al cambiar el estado de una tarea, destacarla, borrarla o deshacer el borrado, y si no hay tareas en ese estado el listado lo dice (*No hay tareas en estado «Hecha».*).
- Buscador de tareas: el listado de tareas personales tiene, al principio de los filtros, una caja *Buscar tareas…* que busca el texto en el título y en la descripción de cada tarea. Se lanza con Enter y no distingue mayúsculas ni tildes: *camion* encuentra *Camión*. Los espacios del principio y del final no cuentan, y una búsqueda vacía muestra todas las tareas. Se combina con los demás filtros (categoría, *Solo destacadas*, *Mostrar completadas* y estado), que conservan el texto al cambiarlos. En el equipo busca tanto en las tareas de cada miembro como en las sin asignar. La búsqueda se mantiene al cambiar el estado de una tarea, destacarla, borrarla o deshacer el borrado. Si no hay ninguna tarea que coincida, sale *No hay tareas que coincidan con «texto».* con un enlace *Quitar búsqueda*, que vuelve al listado con el resto de filtros. El tablero de reparto no tiene buscador.
- Fechas de inicio y de fin: al crear o editar una tarea, personal o de equipo, se pueden poner una fecha de inicio y una de fin, las dos opcionales, con selectores de fecha. La de fin no puede ser anterior a la de inicio: si lo es, la tarea no se crea o no se modifica y se avisa del error. Para quitar una fecha basta con dejar vacío su campo. Las fechas se ven en formato dd/MM/yyyy en la columna *Fechas* del listado de tareas personales, junto a cada tarea en el detalle del equipo (las de cada miembro y las sin asignar) y en el detalle de la tarea: *01/12/2026 → 15/12/2026*, o *Desde 01/12/2026* / *Hasta 15/12/2026* si solo tiene una. Si una tarea sin hacer (ni *Hecha* ni *Descartada*) tiene la fecha de fin ya pasada, sus fechas salen en rojo con la etiqueta *Vencida*; si vence hoy, en naranja con *Vence hoy* (`TareaData.isVencida` / `isVenceHoy`, en el fragmento `fechasTarea`, así que se ve en todas las vistas que muestran fechas). El filtro *Solo vencidas* (`vencidas=true`) deja solo esas tareas en la lista personal, en *Miembros* y en *Estados*, y se conserva al destacar, cambiar de estado, borrar o mover una tarea desde la lista filtrada.
- Estados vacíos con guía: cuando una lista no tiene nada, en lugar de una línea gris sale un bloque con un icono, un título, una frase que explica para qué sirve la sección y un botón para empezar. Es el fragmento `estadoVacio` de `fragments.html`.
  - *Mis tareas*: sin ninguna tarea, «Aún no tienes tareas» con *Nueva tarea*; con todo hecho, «No hay tareas pendientes.»; en *Destacadas*, cómo marcar con la estrella; y si la lista está vacía por los filtros, *Quitar filtros*. La búsqueda sin resultados mantiene su mensaje con *Quitar búsqueda*.
  - *Equipos*: «Todavía no hay equipos» con *Crear equipo*. Con *Solo mis equipos*, «Todavía no estás en ningún equipo»; y si la búsqueda no encuentra ninguno, *Quitar filtros*.
  - *Categorías* (personales y de equipo) e *Hitos*: para qué sirven; el formulario de crear ya está al lado, así que no llevan botón.
  - *Estados*: si los filtros no dejan ninguna tarea, un aviso compacto encima del tablero con *Quitar filtros*.
- Hoy (`/usuarios/{id}/hoy`, el primer enlace del menú y de la barra inferior del móvil, y la página en la que empieza la app): lo que toca hacer, sin tener que mirar *Mis tareas*, el equipo y el calendario por separado. Junta las tareas pendientes personales y las de equipo asignadas al usuario y las agrupa en *Vencidas*, *Hoy*, *Mañana* y *Próximos 7 días*, según su fecha de fin (o la de inicio si no tiene; una ya empezada sin fecha de fin sale en *Hoy*). Las que no tienen fechas o acaban más adelante no salen, y los grupos vacíos tampoco. Cada fila tiene un círculo para marcarla como hecha y la estrella, que vuelven a *Hoy* (`volver`), el título que lleva al detalle, el equipo (que lleva a su *Estados*), la prioridad, las subtareas, las fechas y las categorías. Sin nada, un estado vacío lleva a *Mis tareas*. Los grupos los calcula `AgendaDias`.
- Aviso de vencidas en el menú: *Hoy*, en el menú lateral y en la barra inferior del móvil, lleva un número rojo con las tareas pendientes que ya vencieron o vencen hoy. Cuenta las personales y las de equipo asignadas al usuario; las hechas, las descartadas y las de equipo sin asignar no cuentan. El lector de pantalla lee «Hoy: 3 vencidas o para hoy». Sin ninguna, no sale. En *Mis tareas*, el chip *Solo vencidas* dice cuántas personales vencidas hay. Lo calcula el bean `ContadoresTareas` (`@contadoresTareas` en las plantillas), como `ContadoresEquipo` con los números de las pestañas.
- Calendario: el menú tiene un enlace *Calendario* que muestra las tareas personales en un calendario mensual, con las semanas de lunes a domingo, como en Google Calendar. Cada tarea es una barra que va de su fecha de inicio a la de fin (o un solo día si tiene una sola fecha), como en Google Calendar, en vez de repetirse en cada día: si pasa de una semana a otra se parte en una barra por semana, con el lado recto donde continúa, y si se sale del mes visible llega hasta el borde. En cada semana, las barras van en filas (carriles) para no montarse: como en Google Calendar, arriba la tarea que empezó antes (aunque fuera en otra semana) y, entre las que empiezan el mismo día, la que acaba más tarde; así, las que pasan de una semana a otra siguen en el mismo orden, sin dejar filas vacías, y las cortas rellenan los huecos de debajo (`CalendarioMes.getSemanasBarras`, `BarrasSemana` y `BarraCalendario`). Las tareas sin fechas y las descartadas no salen. El día de hoy va marcado, y se cambia de mes con las flechas o se vuelve al actual con *Hoy*. Cada tarea lleva el color de su categoría (la primera, si tiene varias; gris si no tiene) y, delante, un circulito con su estado, como las tareas de Google Calendar: vacío si está por hacer, a medias si está en progreso y relleno si está hecha (las hechas, además, tachadas y más tenues). Al pulsar una se abre su detalle. En escritorio, una tarea se arrastra a otro día para mover sus fechas, contando desde el día de la barra por el que se coge (cogida por el jueves y soltada en el sábado, se mueve dos días): inicio y fin se mueven a la vez, así que sigue durando lo mismo, y si solo tiene una fecha se mueve esa. Un aviso dice cómo han quedado. También en escritorio, como en Google Calendar, al pulsar el hueco de un día (o al llegar a él con el tabulador y pulsar Intro) se abre junto a él una ventanita para crear una tarea, con ese día de inicio y de fin; arrastrando sobre varios días, del primero al último. Lleva el título y las dos fechas, que se pueden cambiar allí mismo: *Guardar* la crea y vuelve al mismo mes, con la tarea ya en él, y *Más opciones* lleva lo escrito al formulario completo de nueva tarea. Sin título no se crea, y si la fecha de fin es anterior a la de inicio sale el error, como en el formulario. Se cierra con Esc o al pulsar fuera. En el calendario de un equipo la tarea se crea en el equipo, sin asignar. En el móvil, donde la cuadrícula no cabe, se ve la *Agenda*: los días del mes que tienen tareas, uno debajo de otro («Jueves, 10 de diciembre»), con hoy marcado y los títulos enteros. Los equipos tienen su propio calendario con todas sus tareas, asignadas o no, que solo ven sus miembros; en él (y en su Agenda) cada tarea lleva al final los avatares de sus responsables, con su nombre al pasar el ratón, o el avatar neutro si está sin asignar. En «Mis tareas», en la página del equipo y en los calendarios hay un selector *Lista | Calendario* para pasar de una vista a otra. Los calendarios tienen los mismos chips desplegables de categoría y de estado que el listado (en el del equipo, con las categorías del equipo; los estados son los que salen en el calendario, sin *Descartada*), que se combinan entre sí y también filtran la Agenda del móvil (`FiltrosCalendario`). Se conservan al cambiar de mes y al pulsar *Hoy*, y el selector *Lista | Calendario* los lleva a la otra vista: en el personal, la categoría y el estado; en el del equipo, solo la categoría, porque en *Estados* cada estado es una columna.
- Tareas recurrentes: al crear o editar una tarea, personal o de equipo, el desplegable *Se repite*, junto a las fechas, permite elegir *No se repite* (lo que sale por defecto), *Diaria*, *Semanal* o *Mensual*. Una tarea recurrente necesita al menos una fecha, de inicio o de fin: si no tiene ninguna, la tarea no se crea o no se modifica y se avisa del error (*Una tarea recurrente necesita una fecha de inicio o de fin*). Detrás de sus fechas, en el listado de tareas personales, en el detalle de la tarea, en el detalle del equipo y en el tablero, sale *↻ Semanal* (al pasar el ratón, *Se repite cada semana*). Al marcarla como hecha, desde el desplegable de estado o llevándola a *Hecha* en el tablero, se crea la siguiente repetición: una tarea nueva *Por hacer* con el mismo título, descripción, prioridad, estrella, categorías, responsables y recurrencia, y con sus fechas un día, una semana o un mes después. La original queda hecha y deja de repetirse, así que la serie sigue solo en la nueva. Desde el desplegable de estado se avisa con *Se ha creado la siguiente repetición de «título»*. Deshacer el cambio de estado no borra la repetición ya creada.
- Modo claro y oscuro: el botón con la luna / el sol del menú (al pie de la columna, encima del usuario; en móvil, en la barra superior) cambia toda la aplicación entre modo claro y oscuro. En login y registro, que no tienen barra, el botón está en la esquina superior derecha. La elección se guarda en el navegador (`localStorage`), así que se mantiene al cambiar de página, al recargar y al volver a entrar; si nunca se ha elegido, se usa el modo del sistema operativo.
- Idiomas (español e inglés): junto al botón de modo claro/oscuro, en el menú y en las esquinas del login y del registro, el selector «ES · EN» cambia el idioma de la interfaz y vuelve a la misma página. La elección se guarda un año en la cookie `idioma`; sin ella la aplicación sale siempre en español, aunque el navegador o el servidor estén en inglés. Se traducen los textos de la aplicación, no lo que escriben los usuarios (títulos, descripciones, nombres) ni las labels de GitHub. Las fechas van en `dd/MM/yyyy` en los dos idiomas. Está traducida toda la aplicación: el menú, el acceso, la cuenta, las tareas personales, el calendario, las categorías, los equipos (miembros, roles, solicitudes, tareas, tablero, reparto, cronograma e hitos), la pestaña GitHub, la administración de usuarios y las páginas de error. La única excepción son los avisos de errores de la API de GitHub durante la sincronización, que siguen en español (ver [Idiomas](#idiomas)).

## Requisitos

- Java 17 o superior (el proyecto compila para Java 17).
- No hace falta instalar Maven: el proyecto incluye el *wrapper* `./mvnw`.
- Opcional: Docker, para ejecutar la aplicación en un contenedor.

## Instalación

```
$ git clone https://github.com/jpv49-ua/todolist-equipo-06.git
$ cd todolist-equipo-06
```

## Puesta en marcha

### Arranque rápido

El script `arrancar.sh` arranca la aplicación con cada perfil y prepara antes lo que haga falta: contenedores, red, esquema de la base de datos y datos de prueba.

```
$ ./arrancar.sh dev                          # H2 en memoria con los datos de prueba
$ ./arrancar.sh postgres [--datos] [--reset] # app en local + PostgreSQL en el contenedor postgres-develop
$ ./arrancar.sh prod [--datos] [--reset]     # app y PostgreSQL en contenedores en la red network-equipo (perfil postgres-prod)
$ ./arrancar.sh parar                        # para la app de prod y los contenedores de PostgreSQL
```

| Comando | Qué hace |
|---|---|
| `dev` | `./mvnw spring-boot:run`. H2 empieza vacío en cada arranque y `InitDbService` carga los datos de prueba. |
| `postgres` | Crea el contenedor `postgres-develop` si no existe, o lo arranca si está parado. Espera a PostgreSQL y arranca la app en local con el perfil `postgres`. |
| `prod` | Crea la red `network-equipo` y el contenedor `postgres-prod` si faltan, compila, construye la imagen `mads-todolist` y lanza la app en el contenedor `todolist-app` con el perfil `postgres-prod`. Si ya había uno, lo sustituye. |
| `parar` | Quita el contenedor de la app de prod y para los de PostgreSQL. No borra datos. La app de `dev` o `postgres` se para con Ctrl+C. |

En `postgres` y `prod`, si la base de datos está vacía se carga su esquema con `sql/cargar-bd.sh`. Si ya tiene tablas, se usa tal como está.

- `--datos`: si la base de datos está vacía, carga también los [datos de prueba](#datos-de-prueba).
- `--reset`: borra la base de datos y la vuelve a cargar, así que se pierden los datos. En `prod` pide confirmación; `--si` se la salta.

La app queda en [http://localhost:8080](http://localhost:8080/login). Los nombres de contenedores, red, imagen y puertos se pueden cambiar con variables de entorno (`CONTENEDOR_DEV`, `PUERTO_DB`, `CONTENEDOR_PROD`, `RED`, `IMAGEN`, `CONTENEDOR_APP`, `PUERTO_APP`). Por ejemplo: `PUERTO_APP=8081 ./arrancar.sh dev`.

Los apartados siguientes explican cómo hacer lo mismo a mano.

### Con Maven

```
$ ./mvnw spring-boot:run
```

### Generando el jar

```
$ ./mvnw clean package
$ java -jar target/todolist-equipo-06-1.4.0-SNAPSHOT.jar
```

### Con Docker

```
$ ./mvnw clean package
$ docker build -t mads-todolist .
$ docker run -p 8080:8080 mads-todolist
```

En los tres casos la aplicación queda disponible en [http://localhost:8080/login](http://localhost:8080/login).

### Con PostgreSQL

Por defecto se usa H2. Para usar PostgreSQL hay dos perfiles:

- `postgres` (`application-postgres.properties`): usa `ddl-auto=update`, así que crea las tablas solo.
- `postgres-prod` (`application-postgres-prod.properties`): usa `ddl-auto=validate`, así que el esquema tiene que existir antes. Hay que cargar `sql/schema-1.2.0.sql` o `sql/backup11112026.sql`, y después las migraciones `sql/schema-1.2.0-1.3.0.sql`, que adapta la tabla `tareas` a la versión 1.3.0 (añade `comentario`, `equipo_id` y `estado`), y `sql/schema-1.3.0-1.4.0.sql`, que prepara el esquema para la versión 1.4.0 (crea la tabla `categorias`, con su `color`, y añade `categoria_id`, `destacada`, `prioridad`, `fecha_inicio` y `fecha_fin` a `tareas`, y renombra `comentario` a `descripcion`). También se puede cargar directamente el esquema completo de la versión 1.4.0, `sql/schema-1.4.0.sql`, o el backup con datos `sql/backup13122026.sql`, que ya son de la 1.4.0 y no necesitan migraciones.

Los dos perfiles se conectan a la base de datos `mads` usando las variables `POSTGRES_HOST`, `POSTGRES_PORT`, `DB_USER` y `DB_PASSWD` (por defecto `localhost:5432`, `mads`/`mads`). Se pueden sobrescribir con variables de entorno o con argumentos (`--POSTGRES_HOST=...`). El `ENTRYPOINT` del `Dockerfile` pasa los argumentos a `java -jar`, así que `docker run ... imagen --spring.profiles.active=...` funciona.

Al activar uno de estos perfiles se sustituye el perfil `dev`, así que `InitDbService` no carga los datos de prueba. En PostgreSQL se cargan con `sql/cargar-bd.sh --datos` (ver abajo). Para comprobar con qué perfil y base de datos está la aplicación, mira la etiqueta bajo el logo o la página `/about`.

#### A) App en local y base de datos en un contenedor

Lo automatiza `./arrancar.sh postgres` (ver [Arranque rápido](#arranque-rápido)).

```
$ docker run -d --name postgres-develop -p 5432:5432 -e POSTGRES_USER=mads -e POSTGRES_PASSWORD=mads -e POSTGRES_DB=mads postgres:13

# Perfil postgres (crea las tablas solo)
$ ./mvnw spring-boot:run -D spring-boot.run.profiles=postgres

# Perfil postgres-prod (validate): antes hay que cargar el esquema
$ sql/cargar-bd.sh --reset --datos
$ ./mvnw spring-boot:run -D spring-boot.run.profiles=postgres-prod
```

`sql/cargar-bd.sh` aplica en orden las migraciones (`schema-1.2.0.sql`, `schema-1.2.0-1.3.0.sql` y `schema-1.3.0-1.4.0.sql`) dentro del contenedor, cada una en una sola transacción, y se para en el primer error:

- `--reset` borra antes todo el esquema `public`, así que se pierden los datos. Sin `--reset` solo funciona con una base de datos vacía: si ya tiene tablas, avisa y no hace nada.
- `--datos` carga al final los [datos de prueba](#datos-de-prueba) (`sql/datos-prueba-1.4.0.sql`).
- El contenedor es `postgres-develop` por defecto. Para usar otro: `CONTENEDOR=postgres-prod sql/cargar-bd.sh --reset`.

El orden de las migraciones está escrito en el propio script, en la lista `MIGRACIONES`, porque el orden alfabético pone `schema-1.2.0-1.3.0.sql` antes que `schema-1.2.0.sql`. **Al crear una migración nueva hay que añadirla al final de esa lista.**

#### B) App y base de datos en contenedores en la misma red (como en producción)

Lo automatiza `./arrancar.sh prod` (ver [Arranque rápido](#arranque-rápido)).

```
$ docker network create network-equipo
$ docker run -d --name postgres-prod --network network-equipo -e POSTGRES_USER=mads -e POSTGRES_PASSWORD=mads -e POSTGRES_DB=mads postgres:13
$ docker exec -i postgres-prod psql -U mads mads < sql/backup13122026.sql

# O, en lugar del backup, esquema + datos de prueba (borra lo que haya)
$ CONTENEDOR=postgres-prod sql/cargar-bd.sh --reset --datos

$ ./mvnw clean package
$ docker build -t mads-todolist .
$ docker run --rm --network network-equipo -p 8080:8080 mads-todolist --spring.profiles.active=postgres-prod --POSTGRES_HOST=postgres-prod
```

Dentro de la red, la app llega a la base de datos por el nombre del contenedor (`postgres-prod`), no por `localhost`. No hace falta publicar el puerto 5432 porque solo la app accede a la base de datos.

Para tener en producción los [datos de prueba](#datos-de-prueba) se usa `sql/cargar-bd.sh` con `CONTENEDOR=postgres-prod`:

- Se ejecuta en la máquina donde corren los contenedores, porque usa `docker exec`. No hace falta publicar el puerto 5432.
- `--reset` borra todo lo que haya en la base de datos: solo vale para una base de datos de demo o de prácticas, nunca con datos reales.
- Si la app ya está en marcha, es mejor pararla antes y arrancarla después. Cada migración va en su propia transacción, así que mientras se cargan la app vería tablas a medio crear.
- Las contraseñas de prueba son triviales (`admin@ua`/`admin`, `123`): no las uses en una instalación a la que pueda acceder cualquiera.

El backup `sql/backup13122026.sql` es de la versión 1.4.0 y trae datos para probar todo lo que ofrece la aplicación: los datos de prueba (ver [Datos de prueba](#datos-de-prueba)) más un equipo privado, *Club de Lectura* (líder `ana@ua`, contraseña del equipo `1234`), con solicitudes de acceso pendiente (`user@ua`), rechazada y aceptada; categorías de todos los colores; hitos en todos los equipos; tareas recurrentes (diaria, semanal y mensual), una vencida y otra sin fechas; y tareas hechas repartidas en las últimas semanas, para que las estadísticas tengan historia. Sus fechas son fijas y están pensadas para verse el **16/12/2026**: ese día hay una tarea vencida, una para hoy, dos para mañana, el hito *Beta* con retraso, etc. Para enseñarlo otro día, después de cargarlo hay que mover sus fechas con `sql/mover-fechas.sql`, indicando los días que hay entre el 16/12/2026 y ese día (conviene hacerlo el mismo día en que se vaya a enseñar):

```
$ dias=$(( ($(date -d today +%s) - $(date -d 2026-12-16 +%s)) / 86400 ))
$ docker exec -i postgres-prod psql -U mads mads -1 -v ON_ERROR_STOP=1 -v dias=$dias -f - < sql/mover-fechas.sql
```

El script solo se lanza una vez por carga del backup: si se lanza dos veces, mueve las fechas el doble. Para datos con fechas relativas al día en que se cargan, sin este paso, están los datos de prueba (`sql/cargar-bd.sh --datos`), aunque tienen menos variedad. Los backups anteriores (`backup11112026.sql`, de la 1.2.0, y `backup03122026.sql`, de la 1.3.0) necesitan después las migraciones.

El backup es un volcado hecho con `--clean`, así que sus primeras órdenes son `DROP`. En una base de datos vacía esas órdenes dan error, pero `psql` sigue con el resto y el volcado se carga bien.

#### Cambiar la base de datos en caliente

Con los dos contenedores del apartado B en marcha se puede cambiar la base de datos sin parar la app ni la base de datos. Los scripts se lanzan con `docker exec` desde la máquina donde corren los contenedores, así que no hace falta publicar el puerto 5432:

```
# Consola interactiva
$ docker exec -it postgres-prod psql -U mads mads

# Ejecutar un script
$ docker exec -i postgres-prod psql -U mads mads -1 -v ON_ERROR_STOP=1 -f - < sql/fichero.sql
```

- `-f -` lee el script de la entrada estándar. Hace falta para que `-1` tenga efecto, porque `-1` solo se aplica a los scripts pasados con `-f` o `-c`.
- `-1` ejecuta todo el script en una sola transacción: la app sigue viendo los datos viejos hasta que termina y después pasa a los nuevos de golpe.
- `-v ON_ERROR_STOP=1` para en el primer error y, junto con `-1`, deshace todo: la base de datos queda como estaba.

Si la app sigue funcionando sin reiniciarla depende del cambio:

| Cambio | ¿La app sigue funcionando? |
|---|---|
| Datos (`INSERT`, `UPDATE`, `DELETE`) | Sí. Cada petición abre una sesión nueva (`open-in-view=false`), así que la siguiente petición ya ve los datos nuevos. |
| Añadir una tabla, o una columna que admite nulos o tiene valor por defecto | Sí. La app no usa lo nuevo hasta que se despliegue código que lo necesite. |
| Borrar o renombrar una tabla o columna que usa una entidad, o cambiar su tipo | No del todo. La app no se cae, porque `ddl-auto=validate` solo comprueba el esquema al arrancar, pero fallan las peticiones que tocan esas tablas hasta desplegar la versión nueva. |
| Cargar un backup | Sí, en una sola transacción y con el esquema de la versión que está corriendo (ver abajo). |

**Cargar un backup en caliente.** El backup de la 1.4.0 se carga tal cual, en una sola transacción, sobre una base de datos que ya tiene el esquema 1.4.0:

```
$ docker exec -i postgres-prod psql -U mads mads -1 -v ON_ERROR_STOP=1 -f - < sql/backup13122026.sql
```

Los backups anteriores son de la versión 1.3.0 (no tienen la tabla `categorias` ni la columna `tareas.categoria_id`) y la app es la 1.4.0. Cargarlo tal cual no funciona: sus `DROP` fallan porque `categorias` depende de `usuarios` y `equipos`, y aunque se cargara, a `tareas` le faltaría `categoria_id`. Hay que borrar antes `categorias` y aplicar después la migración, todo en la misma transacción:

```
$ { echo 'DROP TABLE IF EXISTS public.categorias CASCADE;'; cat sql/backup03122026.sql sql/schema-1.3.0-1.4.0.sql; } \
    | docker exec -i postgres-prod psql -U mads mads -1 -v ON_ERROR_STOP=1 -f -
```

Mientras se carga, las peticiones de la app que usan esas tablas esperan a que termine la transacción (un par de segundos) en lugar de dar error. Las categorías se pierden, porque el backup no las tiene. Este comando es para una base de datos que ya tiene las tablas; para una vacía, seguid los pasos del apartado B.

Conviene ensayarlo antes en local: levantar los contenedores del apartado B, abrir la app en el navegador, lanzar el script y comprobar que la app sigue respondiendo y muestra los datos nuevos.

#### Comprobación

- Abre [http://localhost:8080/login](http://localhost:8080/login) y entra con un usuario del backup, o regístrate.
- `docker exec -it postgres-prod psql -U mads mads -c '\dt'` debería listar las tablas `usuarios`, `tareas`, `equipos`, `equipo_usuario`, `categorias`, `tarea_categoria`, `tarea_responsable`, `hitos`, `roles_equipo`, `rol_usuario` y `solicitudes_equipo`.
- Si con `postgres-prod` aparece el error `Schema-validation: missing table`, es que no se ha cargado el esquema.
- Para limpiar: `docker rm -f postgres-prod postgres-develop && docker network rm network-equipo`.

### Datos de prueba

La aplicación arranca con el perfil `dev` y usa una base de datos H2 en memoria, así que los datos se pierden al pararla. Al arrancar, la clase `InitDbService` (`src/main/java/madstodolist/service/InitDbService.java`) carga unos datos de prueba. Los mismos datos están en `sql/datos-prueba-1.4.0.sql` para PostgreSQL, y se cargan con `sql/cargar-bd.sh --reset --datos`. Si se cambian en un sitio, hay que cambiarlos también en el otro.

| Email | Contraseña | Nombre | Notas |
|---|---|---|---|
| `user@ua` | `123` | Carlos Sánchez | Usuario principal: tiene tareas personales, categorías y destacadas, y es miembro de Proyecto Web y App Móvil |
| `admin@ua` | `admin` | Administrador | Administrador: tiene 5 tareas personales y no es miembro de ningún equipo |
| `ana@ua` | `123` | Ana García | Tiene tareas personales y la categoría Universidad; miembro de Proyecto Web y App Móvil |
| `luis@ua` | `123` | Luis Pérez | Tiene tareas personales y la categoría Deporte; miembro de Proyecto Web y Marketing |
| `marta@ua` | `123` | Marta López | Tiene tareas personales y la categoría Casa; miembro de App Móvil y Marketing |
| `bloqueado@ua` | `123` | Pepe Bloqueado | Bloqueado: no puede iniciar sesión. Tiene una tarea, que ve si el administrador lo desbloquea |

Además hay:

- **3 equipos**: *Proyecto Web*, con las categorías Backend y Frontend, los hitos *Prototipo* (cerrado) y *Primera versión* y un límite de 2 tareas en progreso, que ya alcanza; *App Móvil*, con la categoría Bugs y el hito *Beta*, con la fecha límite pasada para verlo con retraso; y *Marketing*, del que `user@ua` no es miembro.
- **50 tareas**: personales de todos los usuarios y de equipo, en los tres estados (*Por hacer*, *En progreso* y *Hecha*), algunas destacadas o con descripción, con las tres prioridades (12 *Alta*, 15 *Media* y 9 *Baja*) y 14 *Sin prioridad*, para ver las etiquetas de colores, y en cada equipo alguna sin asignar, para ver la columna «Sin asignar» de la vista de reparto. *Crear la API de usuarios* (Proyecto Web) es de Luis y de Ana, para ver una tarea compartida en las dos columnas del reparto. Nueve tienen [subtareas](#funcionalidades) en la descripción, personales y de equipo y en los tres estados: a medias (*Preparar la mudanza* y *Hacer la declaración de la renta*, de `user@ua`; *Estudiar para el examen de inglés*, de `ana@ua`; *Maquetar la página de inicio* y *Planificar las publicaciones de diciembre*, de equipo), sin empezar (*Organizar el viaje a Lisboa*, *Preparar la versión 1.1*, *Preparar la demo para el cliente*) y todas hechas (*Hacer la compra de la semana*).
- **Líderes y roles**: `user@ua` lidera *Proyecto Web* y en *App Móvil* es un miembro más (lo lidera `marta@ua`), para probar los dos casos de permisos; `luis@ua` lidera *Marketing*. Cada equipo tiene dos roles repartidos entre sus miembros: *Proyecto Web*, Frontend (Ana) y Backend (Luis y Carlos); *App Móvil*, Diseño (Marta) y Desarrollo (Carlos y Ana); *Marketing*, Redes sociales (Marta) y Contenidos (Luis).
- **Categorías personales**: Personal, Trámites y Salud de `user@ua`; Universidad de `ana@ua`; Deporte de `luis@ua`; y Casa de `marta@ua`.

Como ya existe un administrador, la casilla *Registrar como administrador* no aparece en `/registro`.

La consola de H2 está disponible en [http://localhost:8080/h2-console](http://localhost:8080/h2-console) con la URL JDBC `jdbc:h2:mem:dev`.

## Despliegue en Render y Supabase

La app se puede usar desde Internet con dos servicios gratuitos:
- **Render** ejecuta la app. Cada push a `develop`, es decir, cada PR mergeada, la vuelve a desplegar.
- **Supabase** guarda la base de datos PostgreSQL.

El despliegue no cambia nada en local: los perfiles `dev`, `postgres` y `postgres-prod` se arrancan igual con `arrancar.sh`. Lo único propio de Render está en dos ficheros nuevos y en sus variables de entorno:
- `Dockerfile.render`: compila la app dentro de la imagen, porque Render construye desde el repositorio limpio, sin `target/`. El `Dockerfile` de siempre sigue siendo el que usa `./arrancar.sh prod`. Además arranca la app con la consola de H2 (`/h2-console`) desactivada, que en local sigue activa.
- `sql/cargar-bd-remota.sh`: carga el esquema y los datos de prueba en una base de datos remota.

### 1. Base de datos en Supabase

1. Crear un proyecto en [supabase.com](https://supabase.com):
   - plan *Free*, sin conectar el repositorio de GitHub (no hace falta);
   - región europea, mejor cerca de Frankfurt, que es donde va Render;
   - desactivar *Enable Data API* y *Grant API access to new tables automatically*, y activar *Enable RLS on new tables automatically*: la app no usa la API de Supabase;
   - guardar la contraseña de la base de datos. Conviene que sea **solo de letras y números**, porque `%`, `/`, `@`, `:`, `#` o `?` rompen la URL de conexión.
2. En **Connect → Method: Session pooler → Type: URI** copiar la URI. Es de la forma `postgresql://postgres.<ref-del-proyecto>:[YOUR-PASSWORD]@<host-del-pooler>:5432/postgres`.
   - El **usuario** es `postgres.<ref-del-proyecto>`.
   - El **host del pooler** hay que copiarlo **tal cual**, porque depende de la región y del proyecto. Por ejemplo, `aws-0-eu-west-2.pooler.supabase.com` en Londres, o `aws-0-eu-central-1.pooler.supabase.com` / `aws-1-eu-central-1.pooler.supabase.com` en Frankfurt.
   - Hay que usar el *Session pooler*, porque la conexión directa solo funciona por IPv6 y Render usa IPv4.
3. Con Docker arrancado, cargar el esquema y los datos de prueba, cambiando `[YOUR-PASSWORD]` por la contraseña (sin corchetes) y añadiendo `?sslmode=require`:

   ```bash
   BD_URL='postgresql://postgres.<ref-del-proyecto>:<contraseña>@<host-del-pooler>:5432/postgres?sslmode=require' \
     sql/cargar-bd-remota.sh --datos
   ```

   Ejecutarlo en una terminal propia: la contraseña va en el comando.

   Errores frecuentes:
   - `tenant/user ... not found`: el host no es el del proyecto (otra región). Copiarlo de nuevo de *Connect*.
   - `password authentication failed`: la contraseña no es la actual. Tras cambiarla en *Project Settings → Database → Reset database password*, el pooler tarda uno o dos minutos en aceptarla.
   - `invalid percent-encoded token`: la contraseña tiene `%`. Cambiarla por una solo de letras y números.

   - El script ejecuta `psql` en un contenedor temporal, así que no hace falta tenerlo instalado.
   - Quita al vuelo los `ALTER ... OWNER TO mads` de las migraciones, porque en Supabase no existe ese rol.
   - Al terminar activa *Row Level Security* en las tablas. Así la API REST que Supabase publica sobre el esquema `public` no devuelve nada; la app entra como dueña de las tablas y no le afecta.
   - Con `--reset` borra antes las tablas de la app, pidiendo confirmación, y las vuelve a cargar. Solo borra esas tablas, no el esquema `public`.

### 2. App en Render

1. En [render.com](https://render.com): *New → Web Service*, elegir este repositorio y configurar:
   - **Branch**: `develop`
   - **Runtime**: Docker
   - **Dockerfile Path**: `./Dockerfile.render`
   - **Region**: Frankfurt (Render no tiene Londres; es la más cercana a las regiones europeas de Supabase)
   - **Instance Type**: Free
2. Variables de entorno (*Environment*):

   | Variable | Valor |
   |---|---|
   | `SPRING_PROFILES_ACTIVE` | `postgres-prod` |
   | `PORT` | `8080` |
   | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<host-del-pooler>:5432/postgres?sslmode=require` (la URI de Supabase con `jdbc:` delante y sin usuario ni contraseña) |
   | `SPRING_DATASOURCE_USERNAME` | `postgres.<ref-del-proyecto>` |
   | `SPRING_DATASOURCE_PASSWORD` | la contraseña de Supabase |
   | `LOGGING_LEVEL_ORG_HIBERNATE_SQL` | `info` |
   | `LOGGING_LEVEL_MADSTODOLIST` | `info` |

   - Las variables `SPRING_DATASOURCE_*` tienen prioridad sobre `application-postgres-prod.properties`, que en local sigue apuntando a `postgres-prod`.
   - `PORT` le dice a Render en qué puerto escucha la app.
   - Las dos `LOGGING_LEVEL_*` quitan del log el SQL que en local sale en modo *debug*.
3. En *Settings*:
   - **Health Check Path**: `/login`.
   - **Auto-Deploy**: *After CI Checks Pass*, para que solo despliegue si pasan los tests de GitHub Actions.

La app queda en `https://<nombre-del-servicio>.onrender.com`.

### Avisos

- **La app se duerme** tras 15 minutos sin visitas, y la siguiente tarda cerca de un minuto en cargar.
- **Supabase pausa la base de datos** si pasa una semana sin actividad. Avisa antes por correo y se reactiva desde su panel.
- **Contraseñas de prueba**: con los datos de prueba cargados, cualquiera que conozca la URL puede entrar como `admin@ua`/`admin` o `user@ua`/`123`. Conviene cambiarlas desde la app al desplegar.

Para probar la imagen de Render en local:

```bash
docker build -f Dockerfile.render -t mads-todolist-render .
```

## Iniciar sesión con GitHub y Google

En el login y el registro salen los botones **Entrar con GitHub** y **Entrar con Google** cuando el proveedor está configurado. Sin configurar (lo normal en local) no salen, `/login/github` y `/login/google` dan 404 y la app funciona como siempre.

**Cómo funciona** (`OAuthController` y el paquete `oauth`): es OAuth 2.0 con el flujo *authorization code*, sin Spring Security.

1. `/login/{github|google}` guarda en la sesión un valor aleatorio (*state*) y redirige al proveedor.
2. El proveedor pide permiso al usuario y vuelve a `/login/{github|google}/callback` con un código y el mismo *state*. Si el *state* no coincide, no se inicia sesión.
3. La app cambia el código por un token, lee con él el usuario de GitHub o la cuenta de Google y el **email verificado**. El token no se guarda.
4. `UsuarioService.loginExterno` elige el usuario:
   - con GitHub, el que tiene ese usuario de GitHub (columna `usuarios.github_login`, nueva en el esquema 1.4.0);
   - si no, el que tiene ese email, que queda vinculado a la cuenta de GitHub y conserva su contraseña;
   - si no hay ninguno, crea uno nuevo **sin contraseña** y sin ser administrador.
5. Un usuario bloqueado no puede entrar. Si no, se inicia la sesión igual que con contraseña (`ManagerUserSession`).

Un usuario sin contraseña que intenta entrar con su correo ve «no tiene contraseña: entra con GitHub o Google». Desde *Cuenta → Crear contraseña* puede crear una. La cuenta muestra también su usuario de GitHub.

**Configuración** (variables de entorno):

| Variable | Valor |
|---|---|
| `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` | De la OAuth App de GitHub |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Del cliente OAuth de Google |
| `APP_URL` | URL pública de la app, sin `/` final. Por defecto `http://localhost:8080` |

La dirección de vuelta que se registra en cada proveedor es `APP_URL` + `/login/github/callback` o `/login/google/callback`, y tiene que coincidir exactamente.

### GitHub

1. En GitHub: *Settings → Developer settings → OAuth Apps → New OAuth App*. No hace falta ser administrador del repositorio.
   - **Homepage URL**: la de la app (es solo informativa).
   - **Redirect URIs**: una para local y otra para Render (con *Add redirect URI*), así la misma app sirve para las dos:
     - `http://localhost:8080/login/github/callback`
     - `https://todolist-equipo-06.onrender.com/login/github/callback`
   - Sin marcar *Allow wildcard matching* ni *Enable Device Flow*. Para la sincronización de equipos con GitHub, activar *Expire user access tokens* (en *Optional features*): así el token de cada usuario dura 8 horas y la app lo renueva sola. Al entrar da igual, porque ese token se usa una sola vez.
2. Copiar el *Client ID* y generar un *Client secret* (*Generate a new client secret*; solo se ve una vez).
3. Ponerlos en Render (*Environment*) como `GITHUB_CLIENT_ID` y `GITHUB_CLIENT_SECRET`, junto con `APP_URL=https://todolist-equipo-06.onrender.com`.
4. Para la sincronización de equipos con GitHub, además `APP_CLAVE_CIFRADO`, la clave con la que se guardan cifrados los tokens: `openssl rand -base64 32`, una distinta en Render y en local. Sin ella no sale nada de la sincronización. Si se cambia, todos tienen que volver a vincular GitHub.

Para probar en local, ver [En local](#en-local).

### Google (Gmail)

1. En [Google Cloud Console](https://console.cloud.google.com/): crear un proyecto.
2. *APIs y servicios → Pantalla de consentimiento de OAuth* (o *Google Auth Platform*): tipo **Externo**, con el nombre de la app y un email de contacto. Los permisos (`openid`, `email`, `profile`) son básicos y no necesitan verificación de Google. Mientras la app esté *En pruebas*, solo pueden entrar los usuarios de prueba que se añadan ahí; para que entre cualquiera hay que pulsar *Publicar app*.
3. *Credenciales → Crear credenciales → ID de cliente de OAuth*, tipo **Aplicación web**, con dos *URI de redireccionamiento autorizados*:
   - `https://todolist-equipo-06.onrender.com/login/google/callback`
   - `http://localhost:8080/login/google/callback`
4. Poner el *ID de cliente* y el *Secreto del cliente* en Render como `GOOGLE_CLIENT_ID` y `GOOGLE_CLIENT_SECRET`. Para probar en local, ver [En local](#en-local).

### En local

`arrancar.sh` lee las claves del fichero `.env.local`, si existe. Está en `.gitignore`, así que no se sube a GitHub.

1. Copiar la plantilla:

   ```bash
   cp .env.local.example .env.local
   ```

2. Rellenar en `.env.local` las claves de GitHub y de Google. Las de un proveedor que se dejen vacías dejan su botón sin mostrar. Para la sincronización con GitHub, también `APP_CLAVE_CIFRADO` (`openssl rand -base64 32`).
3. Arrancar como siempre: `./arrancar.sh dev`, `./arrancar.sh postgres` o `./arrancar.sh prod`. Al empezar sale «==> Cargando claves de .env.local».
   - En `prod`, `arrancar.sh` pasa las claves al contenedor de la app.
   - `APP_URL` toma el puerto de `PUERTO_APP`; por defecto, `http://localhost:8080`.

Sin `.env.local`, la app arranca exactamente igual que antes y sin botones. También se pueden poner las variables delante del comando, p.ej. `GITHUB_CLIENT_ID=... GITHUB_CLIENT_SECRET=... ./arrancar.sh dev`.

- Hay que abrir la app con `localhost`, no con `127.0.0.1`, y con el puerto registrado en GitHub y Google (8080). Si no, la dirección de vuelta no coincide.
- Las claves se pasan entre compañeros por privado. Nunca en el repositorio, en una issue o en el chat.

### Base de datos

Las columnas `usuarios.github_login`, `tareas.prioridad`, `tareas.fecha_inicio` y `tareas.fecha_fin`, el cambio de `tareas.comentario` a `tareas.descripcion` y las columnas de autoría (`creada_por_id`, `github_autor`, `creada_en` y `actualizada_en`) la tabla `tarea_categoria` (varias categorías por tarea, que sustituye a la columna `tareas.categoria_id`) la tabla `tarea_responsable` (varios responsables por tarea de equipo; `tareas.usuario_id` queda solo para las tareas personales) y los hitos (tabla `hitos` y columna `tareas.hito_id`) el orden del tablero (`tareas.posicion`) el límite de tareas en progreso (`equipos.limite_en_progreso`) el token de GitHub de cada usuario (`usuarios.github_token`, `github_refresh_token`, `github_token_caduca` y `github_refresh_caduca`) y la sincronización de equipos con GitHub (`equipos.github_repo` y `github_sincronizado_en`; `tareas.github_issue`, `github_actualizada_en`, `github_huella`, `github_pendiente` y `github_pendiente_usuario_id`) y su tablero de GitHub Projects (`equipos.github_proyecto`, `github_proyecto_id`, `github_campo_*`, `github_columna_*` y `github_prioridad_*`; `tareas.github_item_id` y `github_tablero_actualizada_en`) y las labels y los milestones (`categorias.github_label_id`, `github_label_nombre` y `github_label_color`; `hitos.github_actualizado_en`, `github_huella`, `github_pendiente` y `actualizado_en`) y la PR que cerró cada tarea (`tareas.github_cerrada_por_pr`) y la recurrencia de cada tarea (`tareas.recurrencia`) y la fecha de completado de cada tarea (`tareas.completada_en`), son los últimos cambios de `sql/schema-1.3.0-1.4.0.sql`. Una base de datos cargada **antes** de añadirlos no las tiene, y con `ddl-auto=validate` (perfil `postgres-prod`) la app no arranca: «Schema-validation: missing column [github_login] in table [usuarios]» o «missing column [prioridad] in table [tareas]» (o `fecha_inicio` o `descripcion`). Para añadir las que falten sin borrar datos (cada `echo` solo si falta esa columna):

```bash
# Contenedores locales (o recargarlos con ./arrancar.sh prod --reset --datos)
echo "ALTER TABLE public.usuarios ADD COLUMN github_login character varying(39);
ALTER TABLE public.usuarios ADD CONSTRAINT usuarios_github_login_key UNIQUE (github_login);" \
  | docker exec -i postgres-prod psql -U mads mads -1
echo "ALTER TABLE public.tareas ADD COLUMN prioridad character varying(255);" \
  | docker exec -i postgres-prod psql -U mads mads -1
# La prioridad pasa a ser opcional: si la columna ya estaba con NOT NULL, al guardar una tarea
# «Sin prioridad» falla («null value in column "prioridad"»). ddl-auto=update no lo quita solo,
# así que también hace falta en postgres-develop (perfil postgres), cambiando el contenedor:
echo "ALTER TABLE public.tareas ALTER COLUMN prioridad DROP NOT NULL;" \
  | docker exec -i postgres-prod psql -U mads mads -1
echo "ALTER TABLE public.tareas ADD COLUMN fecha_inicio date;
ALTER TABLE public.tareas ADD COLUMN fecha_fin date;" \
  | docker exec -i postgres-prod psql -U mads mads -1
# El comentario pasa a ser la descripción: se renombra la columna para no perder los textos
echo "ALTER TABLE public.tareas RENAME COLUMN comentario TO descripcion;
ALTER TABLE public.tareas ALTER COLUMN descripcion TYPE text;" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Autoría y fechas de creación y de última modificación
echo "ALTER TABLE public.tareas ADD COLUMN creada_por_id bigint;
ALTER TABLE public.tareas ADD CONSTRAINT fk_tareas_creada_por FOREIGN KEY (creada_por_id) REFERENCES public.usuarios(id);
ALTER TABLE public.tareas ADD COLUMN github_autor character varying(39);
ALTER TABLE public.tareas ADD COLUMN creada_en timestamp without time zone NOT NULL DEFAULT current_timestamp;
ALTER TABLE public.tareas ADD COLUMN actualizada_en timestamp without time zone NOT NULL DEFAULT current_timestamp;" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Varias categorías por tarea: se copia la que tenía cada una y se quita la columna vieja
echo "CREATE TABLE public.tarea_categoria (fk_tarea bigint NOT NULL REFERENCES public.tareas(id),
  fk_categoria bigint NOT NULL REFERENCES public.categorias(id), PRIMARY KEY (fk_tarea, fk_categoria));
INSERT INTO public.tarea_categoria SELECT id, categoria_id FROM public.tareas WHERE categoria_id IS NOT NULL;
ALTER TABLE public.tareas DROP COLUMN categoria_id;" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Varios responsables por tarea de equipo: se copia el que tenía cada una, y usuario_id
# se queda solo en las tareas personales
echo "CREATE TABLE public.tarea_responsable (fk_tarea bigint NOT NULL REFERENCES public.tareas(id),
  fk_usuario bigint NOT NULL REFERENCES public.usuarios(id), PRIMARY KEY (fk_tarea, fk_usuario));
INSERT INTO public.tarea_responsable SELECT id, usuario_id FROM public.tareas
  WHERE equipo_id IS NOT NULL AND usuario_id IS NOT NULL;
UPDATE public.tareas SET usuario_id = NULL WHERE equipo_id IS NOT NULL;" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Hitos del equipo y el hito de cada tarea
echo "CREATE TABLE public.hitos (id bigserial PRIMARY KEY, nombre varchar(255) NOT NULL, descripcion text,
  fecha_limite date, cerrado boolean NOT NULL DEFAULT false,
  equipo_id bigint NOT NULL REFERENCES public.equipos(id), github_milestone integer,
  UNIQUE (equipo_id, github_milestone));
ALTER TABLE public.tareas ADD COLUMN hito_id bigint REFERENCES public.hitos(id);" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Orden del tablero: las tareas de equipo que ya había, por id dentro de su equipo
echo "ALTER TABLE public.tareas ADD COLUMN posicion integer;
UPDATE public.tareas t SET posicion = n.fila FROM (SELECT id, row_number() OVER (PARTITION BY equipo_id ORDER BY id) AS fila
  FROM public.tareas WHERE equipo_id IS NOT NULL) n WHERE t.id = n.id;" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Límite de tareas en progreso del equipo
echo "ALTER TABLE public.equipos ADD COLUMN limite_en_progreso integer;" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Token de GitHub de cada usuario para sincronizar
echo "ALTER TABLE public.usuarios ADD COLUMN github_token text;
ALTER TABLE public.usuarios ADD COLUMN github_refresh_token text;
ALTER TABLE public.usuarios ADD COLUMN github_token_caduca timestamp without time zone;
ALTER TABLE public.usuarios ADD COLUMN github_refresh_caduca timestamp without time zone;" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Equipos conectados a GitHub y tareas sincronizadas con issues
echo "ALTER TABLE public.equipos ADD COLUMN github_repo character varying(140);
ALTER TABLE public.equipos ADD CONSTRAINT equipos_github_repo_unico UNIQUE (github_repo);
ALTER TABLE public.equipos ADD COLUMN github_sincronizado_en timestamp without time zone;
ALTER TABLE public.tareas ADD COLUMN github_issue integer;
ALTER TABLE public.tareas ADD COLUMN github_actualizada_en timestamp without time zone;
ALTER TABLE public.tareas ADD COLUMN github_huella character varying(64);
ALTER TABLE public.tareas ADD COLUMN github_pendiente boolean NOT NULL DEFAULT false;
ALTER TABLE public.tareas ADD COLUMN github_pendiente_usuario_id bigint;
ALTER TABLE public.tareas ADD CONSTRAINT tareas_github_pendiente_usuario_fk
    FOREIGN KEY (github_pendiente_usuario_id) REFERENCES public.usuarios(id);
ALTER TABLE public.tareas ADD CONSTRAINT tareas_equipo_issue_unica UNIQUE (equipo_id, github_issue);" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Tablero de GitHub Projects de los equipos conectados
echo "ALTER TABLE public.equipos ADD COLUMN github_proyecto character varying(255);
ALTER TABLE public.equipos ADD COLUMN github_proyecto_id character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_campo_estado_id character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_columna_todo character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_columna_progreso character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_columna_hecha character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_campo_inicio_id character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_campo_fin_id character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_campo_prioridad_id character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_prioridad_alta character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_prioridad_media character varying(100);
ALTER TABLE public.equipos ADD COLUMN github_prioridad_baja character varying(100);
ALTER TABLE public.tareas ADD COLUMN github_item_id character varying(100);
ALTER TABLE public.tareas ADD COLUMN github_tablero_actualizada_en timestamp without time zone;" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Labels de las categorías y milestones de los hitos
echo "ALTER TABLE public.categorias ADD COLUMN github_label_id character varying(100);
ALTER TABLE public.categorias ADD COLUMN github_label_nombre character varying(255);
ALTER TABLE public.categorias ADD COLUMN github_label_color character varying(20);
ALTER TABLE public.hitos ADD COLUMN github_actualizado_en timestamp without time zone;
ALTER TABLE public.hitos ADD COLUMN github_huella character varying(64);
ALTER TABLE public.hitos ADD COLUMN github_pendiente boolean NOT NULL DEFAULT false;
ALTER TABLE public.hitos ADD COLUMN actualizado_en timestamp without time zone NOT NULL DEFAULT now();
ALTER TABLE public.hitos ADD CONSTRAINT hitos_equipo_milestone_unico UNIQUE (equipo_id, github_milestone);" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Pull request que cerró cada tarea
echo "ALTER TABLE public.tareas ADD COLUMN github_cerrada_por_pr integer;" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Recurrencia de cada tarea
echo "ALTER TABLE public.tareas ADD COLUMN recurrencia character varying(255);" \
  | docker exec -i postgres-prod psql -U mads mads -1
# Fecha de completado: a las ya hechas se les pone la de su última modificación (aproximada)
echo "ALTER TABLE public.tareas ADD COLUMN completada_en timestamp;
UPDATE public.tareas SET completada_en = actualizada_en WHERE estado = 'DONE';" \
  | docker exec -i postgres-prod psql -U mads mads -1
```

En Supabase, las mismas sentencias en el *SQL Editor*. Con el perfil `postgres` las columnas nuevas no hacen falta, porque usa `ddl-auto=update` y Hibernate las crea solo. El cambio de `comentario` a `descripcion`, el de `categoria_id` a `tarea_categoria` y el de los responsables a `tarea_responsable` sí: Hibernate crearía una columna `descripcion` vacía y los comentarios se quedarían en la columna vieja, sin verse. Lo mismo con las categorías y los responsables: Hibernate crearía `tarea_categoria` y `tarea_responsable` vacías, y las tareas de equipo saldrían sin asignar. Para no perder nada, esas tres sentencias también en `postgres-develop` antes de arrancar.

## Tests

```
$ ./mvnw test
```

Para ejecutarlos contra PostgreSQL, que es lo que hace la integración continua:

```
$ ./mvnw test -D spring.profiles.active=postgres
```

El perfil `postgres` de los tests (`src/test/resources/application-postgres.properties`) usa la base de datos `mads_test`, no `mads`, así que hay que crearla antes. Por ejemplo, con el contenedor del modo A:

```
$ docker exec postgres-develop createdb -U mads mads_test
```

Por defecto, los tests usan su propia base de datos H2 en memoria (`src/test/resources/application.properties`) y la limpian antes de cada test con `clean-db.sql`.

- **Repositorio** (`repository`): mapeo JPA de las entidades.
- **Servicio** (`service`): lógica de negocio contra la base de datos.
- **Web** (`controller`): peticiones HTTP con `MockMvc`. El `ManagerUserSession` se moquea para simular el usuario logeado.

### Integración continua

Hay dos workflows de tests de GitHub Actions en `.github/workflows`, que se ejecutan en cada `push` con JDK 17 (Temurin). Entre los dos cubren los tres perfiles:

| Workflow | Job | Perfil | Base de datos |
|---|---|---|---|
| Developer tests | `launch-tests` | ninguno | H2 en memoria |
| Integration tests | `container-job` | `postgres` | PostgreSQL 13 (`mads_test`); Hibernate crea las tablas |
| Integration tests | `container-job-prod` | `postgres-prod` | PostgreSQL 13 (`mads`); el esquema se carga antes con `sql/cargar-bd.sh` y Hibernate solo lo valida |

`container-job-prod` es el que comprueba que las migraciones de `sql/` generan exactamente el esquema que esperan las entidades. **Al cambiar una entidad hay que añadir su migración a `sql/` y a la lista `MIGRACIONES` de `sql/cargar-bd.sh`**. Si no, este job falla con un error de `Schema-validation`.

El perfil `dev` solo se diferencia de los tests sin perfil en que `InitDbService` carga los datos de prueba al arrancar. Por eso no tiene un job propio: lo comprueba `InitDbServiceTest`, que arranca con `@ActiveProfiles("dev")` (siempre con H2) y verifica los datos cargados. Se ejecuta en todos los jobs. Si los datos de prueba dejan de ser válidos, por ejemplo por un campo obligatorio nuevo, este test falla.

### Releases automáticas

El workflow *Release* (`.github/workflows/release.yml`) se ejecuta en cada `push` a `main`, es decir, al hacer merge de una PR a `main`. Lee la `<version>` del `pom.xml` y crea la release de GitHub con tag `X.Y.Z`, título `ToDoList X.Y.Z` y las notas generadas por GitHub (PRs desde la release anterior). Si la versión acaba en `-SNAPSHOT`, o la release de esa versión ya existe, no hace nada. Por eso, antes de hacer el merge a `main` hay que quitar el `-SNAPSHOT` de la versión del `pom.xml`.

## Funcionamiento interno

La aplicación sigue una arquitectura en capas. Todo el código está en el paquete `madstodolist`:

```
Navegador ──► Controller ──► Service ──► Repository ──► Base de datos (H2 / PostgreSQL)
                 │              │
             plantillas     DTOs (UsuarioData, TareaData, EquipoData, CategoriaData)
             Thymeleaf
```

| Paquete | Responsabilidad |
|---|---|
| `model` | Entidades JPA `Usuario`, `Tarea`, `Equipo`, `Categoria` e `Hito` (hito de un equipo; cada tarea de equipo puede estar en uno, `Tarea.hito`). `Usuario` y `Tarea` tienen una relación uno a muchos; `Tarea` pertenece a un usuario (tarea personal) o a un equipo (con cero, uno o varios responsables: `responsables`, tabla `tarea_responsable`), y tiene además una `descripcion` opcional en Markdown, un `estado` (enum `EstadoTareaEnum`: `TODO`, `IN_PROGRESS`, `DONE`, `DESCARTADA`) el booleano `destacada` (por defecto `false`) y una `prioridad` (enum `PrioridadTareaEnum`: `BAJA`, `MEDIA`, `ALTA`; por defecto `MEDIA`) y las fechas opcionales `fechaInicio` y `fechaFin` (`LocalDate`, columnas `date`); `Usuario` y `Equipo`, una relación muchos a muchos. Una `Categoria` pertenece a un usuario o a un equipo, y cada `Tarea` puede tener varias (tabla `tarea_categoria`). Cada `Tarea` guarda también quién la creó (`creadaPor`) y cuándo se creó y se cambió por última vez (`creadaEn` y `actualizadaEn`). `Usuario` incluye los atributos `admin` y `bloqueado`. |
| `repository` | Interfaces Spring Data (`UsuarioRepository`, `TareaRepository`, `EquipoRepository`, `CategoriaRepository`). |
| `service` | Lógica de negocio y transacciones (`UsuarioService`, `TareaService`, `EquipoService`, `CategoriaService`). Devuelve DTOs, no entidades. Los errores se señalan con una excepción por servicio (`UsuarioServiceException`, `TareaServiceException`, `EquipoServiceException`, `CategoriaServiceException`). `InitDbService` carga los datos iniciales en el perfil `dev`. |
| `dto` | Objetos de transferencia (`UsuarioData`, `TareaData`, `EquipoData`, `CategoriaData`) y de formularios (`LoginData`, `RegistroData`, `PerfilData`, `PasswordData`). `CalendarioMes` y `DiaCalendario` forman la cuadrícula de un mes del calendario. `ColumnaReparto` es una columna del tablero de reparto y `AvatarMiembro` calcula las iniciales, el nombre corto y el color del avatar de cada miembro. La conversión entre entidades y DTOs se hace con ModelMapper (`config/ModelMapperConfig`). |
| `controller` | Controladores Spring MVC que atienden las peticiones y eligen la plantilla. |
| `controller/exception` | Excepciones anotadas con `@ResponseStatus` que se traducen en códigos HTTP: 401 (usuario no logeado, no administrador o no miembro del equipo) y 404 (usuario, tarea, equipo o categoría no encontrados). |
| `authentication` | `ManagerUserSession`: guarda en la sesión HTTP el id del usuario logeado. |

### Equipos

`Equipo` es el lado propietario de la relación muchos a muchos con `Usuario` (tabla `equipo_usuario`). JPA no actualiza los dos lados de la relación automáticamente, así que `Equipo.addUsuario` y `Equipo.removeUsuario` modifican ambas colecciones, y `EquipoService.eliminarEquipo` quita a todos los miembros y borra las tareas y las categorías del equipo antes de borrar el equipo. Eliminar un equipo nunca elimina a sus usuarios ni sus tareas personales.

`EquipoService` lanza `EquipoServiceException` si el nombre del equipo es vacío, si el equipo o el usuario no existen, si se añade un usuario que ya pertenece al equipo o si se elimina uno que no pertenece.

Al salir de un equipo o ser expulsado (`EquipoService.eliminarUsuarioDeEquipo`), sus tareas del equipo no se borran: deja de ser responsable de ellas, y las que solo eran suyas pasan a *Sin asignar*. En un equipo conectado a GitHub, el interceptor de sincronización envía esas tareas y se le quita como assignee de sus issues; si alguien la cambió en GitHub en ese momento, sigue allí y aparece en la tarea como `@login`, que se puede quitar desde el reparto. También pierde sus roles del equipo, y no los recupera si vuelve a entrar. `RolEquipoService.rolesEquipo` y `rolesPorMiembro` solo muestran a los miembros actuales, por si alguien salió antes de este cambio.

### Categorías

`Categoria` sigue el mismo patrón que `Tarea`: tiene un `usuario` o un `equipo` propietario (el otro queda a `null`). Tiene además un `color` (enum `ColorCategoriaEnum`, guardado como texto, por defecto `GRIS`) con su nombre y su código hexadecimal; las vistas lo usan como fondo de la etiqueta de la categoría. `Tarea` tiene una relación muchos a uno opcional con `Categoria` (columna `categoria_id`).

- `CategoriaService` lanza `CategoriaServiceException` si el nombre está vacío, si el propietario no existe o si ya tiene una categoría con ese nombre (sin distinguir mayúsculas). Dos usuarios o equipos distintos sí pueden tener categorías con el mismo nombre.
- `CategoriaService.borraCategoria` quita la categoría de sus tareas antes de borrarla, así que las tareas nunca se borran con ella.
- `TareaService.asignaCategoria` solo acepta categorías del mismo propietario que la tarea: del usuario si es personal, del equipo si es de equipo. Con `null` quita la categoría.
- `TareaService.allTareasUsuario(idUsuario, idCategoria)` y `allTareasEquipo(idEquipo, idCategoria)` filtran por categoría; con `idCategoria` a `null` devuelven todas.

### Tareas destacadas

`Tarea` tiene el atributo `destacada` (columna `destacada boolean not null default false`; el `default` permite que `ddl-auto=update` añada la columna a una tabla que ya tiene filas). Es de la tarea y no de cada usuario, así que en un equipo todos los miembros ven la misma estrella.

- `TareaService.cambiaDestacada(idTarea, destacada)` recibe el valor nuevo en lugar de alternarlo, así que repetir la petición no deshace el cambio.
- `allTareasUsuario(idUsuario, idCategoria, soloDestacadas)` y `allTareasEquipo(idEquipo, idCategoria, soloDestacadas)` reutilizan el filtro por categoría y, si `soloDestacadas` es `true`, se quedan solo con las destacadas.

### Prioridad de las tareas

`Tarea` tiene el atributo `prioridad` (enum `PrioridadTareaEnum`, guardado como texto; columna `prioridad varchar(255)`, sin `default`). Es opcional: `null` es *Sin prioridad*, como una issue de GitHub sin prioridad, y es como empieza una tarea nueva. Las filas que ya existían quedan sin prioridad al añadir la columna. En una base de datos donde la columna se creó con `default 'MEDIA'` no hace falta cambiar nada: Hibernate siempre escribe la prioridad al insertar, así que ese `default` no se aplica. Igual que `ColorCategoriaEnum`, cada valor tiene su descripción y su código hexadecimal, con contraste suficiente para escribir encima en blanco: `BAJA` (verde, `#1e7e34`), `MEDIA` (naranja, `#c35400`) y `ALTA` (rojo, `#c82333`).

- `TareaService.asignaPrioridad(idTarea, prioridad)` lanza `TareaServiceException` si la tarea no existe; con `null` deja la tarea sin prioridad.
- `TareaService.restauraTarea` conserva la prioridad (o que no tenga) al deshacer el borrado de una tarea.
- Al crear y al editar una tarea (personal o de equipo), los controladores llaman a `asignaPrioridad` si el formulario trae el parámetro `prioridad`; vacío (*Sin prioridad*) la quita, y si no viene, no se toca. Los formularios reciben `prioridades` en el modelo y marcan la opción elegida con `th:selected` (no con `th:field`, que no marca la opción vacía); al crear, sale seleccionada *Sin prioridad* (opción vacía), y al editar, la actual.
- La etiqueta es el fragmento `insigniaPrioridad (prioridad)` de `fragments.html`, que usan el listado de tareas personales y los tableros del equipo. Sin prioridad no pinta nada.

### Filtro por estado

- `TareaService.allTareasUsuario(idUsuario, idCategoria, soloDestacadas, verCompletadas, estado)` y `allTareasEquipo(idEquipo, idCategoria, soloDestacadas, verCompletadas, estado)` aplican los filtros anteriores y se quedan con las tareas del estado pedido; con `estado` a `null` no filtran por estado. Si se pide un estado, `verCompletadas` se ignora (así *Hecha* muestra las hechas).
- El listado y el detalle del equipo reciben el filtro como parámetro `estado` (`?estado=IN_PROGRESS`). En los formularios de cada tarea viaja como `filtroEstado`, porque en `POST …/estado` el parámetro `estado` es el estado nuevo de la tarea; el fragmento `filtrosListado` lo añade como campo oculto y `añadeFiltros` (en `TareaController` y en `EquipoController`) lo devuelve a la redirección como `estado`.
- El desplegable es el fragmento `desplegableEstado` de `fragments.html`, común a los dos listados.

### Buscador de tareas

- `TareaService.allTareasUsuario(idUsuario, idCategoria, soloDestacadas, verCompletadas, estado, buscar)` y `allTareasEquipo(idEquipo, idCategoria, soloDestacadas, verCompletadas, estado, buscar)` aplican los filtros anteriores y se quedan con las tareas que tienen el texto en el título o en el comentario. Con `buscar` a `null`, vacío o solo con espacios no filtran por texto.
- Para no distinguir mayúsculas ni tildes, `normaliza` pasa el texto buscado, el título y el comentario a forma NFD con `java.text.Normalizer` (separa "ó" en "o" + tilde), les quita las marcas diacríticas (`\p{M}`) y los pasa a minúsculas con `Locale.ROOT`. Un comentario `null` cuenta como vacío. La búsqueda se hace en memoria sobre la lista ya filtrada, como el resto de filtros, no en la consulta a la base de datos.
- El listado y el detalle del equipo reciben el texto como parámetro `buscar` (`?buscar=cebolla`), y con el mismo nombre viaja en los formularios de cada tarea, porque no choca con ningún otro parámetro. El fragmento `filtrosListado` lo añade como campo oculto solo si hay búsqueda, así que lo llevan los formularios de estado, estrella y borrar y el de *Deshacer*; `añadeFiltros` (en `TareaController` y en `EquipoController`) lo devuelve a la redirección si no está vacío.
- La caja es el fragmento `cajaBuscar` de `fragments.html` (`<input type="search" name="buscar">`, clase `chip-buscar` de `app.css`). Está dentro del formulario GET de los filtros, así que Enter lo envía sin JavaScript, por ser su único campo de texto, y al cambiar otro filtro se envía también el texto.
- El enlace *Quitar búsqueda* usa `urlQuitarBusqueda`, que cada controlador construye con `urlListado` (`UriComponentsBuilder`) poniendo solo los filtros activos.

### Fechas de inicio y de fin

- `TareaService.compruebaFechas(fechaInicio, fechaFin)` lanza `TareaServiceException` («La fecha de fin no puede ser anterior a la de inicio») si las dos fechas existen y la de fin es anterior; con alguna `null` no comprueba nada.
- `TareaService.asignaFechas(idTarea, fechaInicio, fechaFin)` comprueba las fechas y las guarda; con `null` quita esa fecha. Lanza `TareaServiceException` si la tarea no existe. `restauraTarea` (deshacer el borrado) conserva las fechas.
- Al crear y al editar una tarea (personal o de equipo), los controladores llaman primero a `compruebaFechas`, para no crear ni cambiar nada si las fechas no son válidas, y después a `asignaFechas`. En las tareas personales el error se muestra en el mismo formulario; en las de equipo vuelve al formulario con el error en el flash.
- `TareaData` lleva `@DateTimeFormat(iso = ISO.DATE)` en las dos fechas para recibir el valor de los `<input type="date">` (un campo vacío llega como `null`).
- Los campos de los formularios son el fragmento `camposFechas` y la forma de mostrarlas en los listados, el fragmento `fechasTarea`, los dos en `fragments.html`.

### Calendario

- `TareaService.tareasUsuarioEnPeriodo(idUsuario, desde, hasta)` y `tareasEquipoEnPeriodo(idEquipo, desde, hasta)` devuelven las tareas que ocupan algún día del periodo, sin las descartadas (como en el reparto, no son trabajo de nadie). La regla está en `TareaData.seSolapaCon(desde, hasta)`: una tarea ocupa del inicio al fin, un solo día si solo tiene una fecha, y ninguno si no tiene fechas.
- `CalendarioMes(mes, hoy, tareas)` monta las semanas completas de lunes a domingo, desde `primerDiaVisible(mes)` hasta `ultimoDiaVisible(mes)` (con los últimos días del mes anterior y los primeros del siguiente). Cada `DiaCalendario` sabe si es del mes, si es hoy y qué tareas lo ocupan. También da el mes anterior, el siguiente y el título en el idioma que recibe (*Diciembre de 2026* / *December 2026*); sin idioma, en español, sea cual sea el del navegador o el del servidor.
- `GET /usuarios/{id}/calendario?mes=2026-12` (`TareaController`) y `GET /equipos/{id}/calendario?mes=2026-12` (`EquipoController`, solo miembros) piden al servicio las tareas de los días visibles y usan la misma plantilla, `calendario.html`. Sin `mes`, se muestra el mes actual.
- El selector de vista es el fragmento `selectorVista (urlLista, urlCalendario, activa)` de `fragments.html`.
- Arrastrar: `calendario.js` marca la celda sobre la que pasa la tarea y, al soltarla, envía `#formMoverFechas` a `data-url` con `dias` = día de destino − día de la celda de la que salió (`data-fecha` y `data-dia`). `POST /tareas/{id}/fechas/mover` (solo su dueño) y `POST /equipos/{id}/tareas/{idTarea}/fechas/mover` (solo miembros) llaman a `TareaService.desplazaFechas(idTarea, dias)` y vuelven al calendario con `volver`. El aviso o el error los pone `MoverFechas`. Una tarea sin fechas no se mueve.
- Agenda: `calendario.html` la genera de las mismas semanas, filtrando los días del mes con tareas; `DiaCalendario.getNombreLargo()` da el encabezado en español. Por CSS, por debajo de 768 px se oculta la cuadrícula y se muestra la agenda.

### Tareas recurrentes

- `RecurrenciaTareaEnum` (`DIARIA`, `SEMANAL` y `MENSUAL`) tiene su descripción y `siguiente(fecha)`, que suma un día, una semana o un mes. Como usa `plusMonths`, un día que no existe en el mes siguiente pasa al último día de ese mes: el 31 de enero pasa al 28 (o 29) de febrero.
- `Tarea.recurrencia` se guarda como texto (`@Enumerated(EnumType.STRING)`) en la columna `tareas.recurrencia`, que admite nulos: `null` es que la tarea no se repite.
- `TareaService.compruebaRecurrencia(recurrencia, fechaInicio, fechaFin)` lanza `TareaServiceException` («Una tarea recurrente necesita una fecha de inicio o de fin») si hay recurrencia y ninguna fecha. `asignaRecurrencia(idTarea, recurrencia)` la comprueba con las fechas que ya tiene la tarea y la guarda; con `null` la quita.
- Al crear y al editar una tarea, personal o de equipo, los controladores llaman a `compruebaFechas` y a `compruebaRecurrencia` antes de tocar nada, y a `asignaRecurrencia` después de `asignaFechas`, cuando la tarea ya tiene sus fechas nuevas. Los errores se muestran como los de las fechas.
- `cambiaEstadoTarea` y `mueveTarea` (la del tablero) llaman, antes de guardar, al método privado `creaSiguienteRepeticion`, que solo hace algo si la tarea es recurrente, pasa a `DONE` y antes no estaba cerrada (ni hecha ni descartada):
  - Crea la nueva con `nuevaTareaUsuario` o `nuevaTareaEquipo`, como cualquier tarea nueva: al final de su columna del tablero, con su creador y, si el equipo está conectado a GitHub, pendiente de crear su issue.
  - Copia el título, la descripción, la prioridad, la estrella, las categorías, la recurrencia y los responsables que siguen en el equipo, y avanza con `siguiente` solo las fechas que tenga la original. No copia el hito, el estado ni nada de GitHub.
  - Quita la recurrencia de la original, así que volver a completarla después de deshacer no crea otra repetición.
- Los tres controladores (`TareaController`, `EquipoController` y `EstadosController`) usan las sobrecargas de `cambiaEstadoTarea` y `mueveTarea` con el id del usuario logeado, que queda como creador de la repetición de una tarea de equipo (sin él, se usaría el creador de la original).
- Para saber si se ha creado la repetición, `TareaController.mensajeSiguienteRepeticion` compara la tarea antes y después del cambio: la original solo pierde la recurrencia en ese caso. El aviso va en el flash `mensaje` del desplegable de estado (personal y de equipo); el tablero mantiene su «… pasa a Hecha».
- `restauraTarea` (deshacer el borrado) conserva la recurrencia.
- El desplegable *Se repite* está en el fragmento `camposFechas`, y el indicador es el fragmento `recurrenciaTarea` (con `title` y `aria-label`), que `fechasTarea` añade detrás de las fechas. Los dos están en `fragments.html`.
- Queda fuera: los intervalos a medida (cada dos semanas, ciertos días de la semana…), el fin de la serie y sincronizar la recurrencia con GitHub. La recurrencia no sale en la issue ni en GitHub Projects, y una tarea que se cierra desde GitHub (al cerrar su issue o mergear su pull request) no crea la siguiente repetición, porque la sincronización cambia el estado sin pasar por `TareaService`.

### Equipos conectados a GitHub

Opcional, y solo con `APP_CLAVE_CIFRADO` y el login con GitHub configurados: sin ellos no aparece nada y los equipos funcionan igual que siempre.

1. Cada miembro vincula su GitHub en *Cuenta → Vincular GitHub*.
2. Alguien conecta el equipo en su pestaña *GitHub*: elige uno de sus repositorios públicos en los que puede escribir, o escribe `dueño/nombre`. Se importan las issues abiertas y las cerradas en los últimos 30 días (sin las pull requests). Las tareas que el equipo ya tenía se quedan solo en la app, con un botón *Subir a GitHub* en la ficha del equipo.
3. Desde entonces:
   - Cada cambio en una tarea sincronizada, y cada tarea nueva, se envía a GitHub con el token de quien lo hace: en GitHub sale a su nombre. Un miembro sin GitHub vinculado ve las tareas, pero no puede cambiar las sincronizadas ni crear tareas.
   - Los cambios hechos en GitHub llegan al abrir cualquier página del equipo (si hace más de un minuto de la última vez), cada 5 minutos y con *Sincronizar ahora*.
   - Si una tarea ha cambiado en los dos sitios, gana el cambio más reciente.
   - Si GitHub no responde, el cambio queda pendiente y se reintenta en la siguiente sincronización, con el token de quien lo hizo.
   - Si una issue se cierra al mergear una pull request («Closes #44»), su tarea pasa a *Hecha* y en el tablero pone «Hecha al mergear la PR #91», con enlace.
   - Borrar una tarea cierra su issue como *not planned*; *Deshacer* la reabre. Una issue cerrada como *not planned* en GitHub no borra la tarea: pasa a *Descartada*.
4. *Desconectar* (con confirmación) borra del equipo las tareas que están en GitHub; en GitHub no se toca nada.

**Categorías y labels.** Cada categoría del equipo es una label del repositorio. Al conectar se emparejan por nombre (sin distinguir mayúsculas y sin cambiar colores) y cada label que solo está en GitHub crea una categoría con el color de la paleta más parecido. Desde entonces se siguen por el id de la label: renombrarla o cambiarle el color en GitHub lo cambia en la app (el color, solo si el más parecido de la paleta es otro), y borrarla borra la categoría. Una categoría nueva de la app crea su label la primera vez que la usa una tarea sincronizada, y borrarla en la app (con aviso) borra su label. Al desconectar, las categorías se quedan.

**Hitos y milestones.** Cada hito es un milestone: nombre, descripción, fecha límite y abierto o cerrado. Al conectar se importan todos los milestones; los hitos que ya había se quedan en la app con un botón *Subir a GitHub*. Crear, cambiar, cerrar o borrar (con aviso) un hito cambia su milestone, y al revés en cada sincronización; si cambia en los dos sitios, gana el cambio más reciente. El hito de una tarea es el milestone de su issue. Al desconectar se borran los hitos que vienen de GitHub. Sin GitHub vinculado no se pueden cambiar los hitos de un equipo conectado.

**Tablero de GitHub Projects** (opcional, en la misma pestaña): se pone la dirección del tablero (`https://github.com/users/<dueño>/projects/<n>` o `.../orgs/<organización>/projects/<n>`) y la app empareja sus campos por nombre: *Status* con sus columnas *Todo* / *In Progress* / *Done* (o *Por hacer* / *En progreso* / *Hecha*), *Start date* e *Inicio*, *Target date* / *End date* / *Fin*, y *Priority* / *Prioridad* con *High* / *Medium* / *Low*, *Alta* / *Media* / *Baja* o *P0* / *P1* / *P2*. En los desplegables de la prioridad, cada opción dice a qué prioridad corresponde (*P0* se ve como «Alta (P0)», *High* como «Alta (High)»), aunque en GitHub conserva su nombre. Se puede cambiar cada uno o dejarlo en «No sincronizar». Si el repositorio está vinculado a algún tablero abierto, la pestaña lo sugiere con un botón «Usar este tablero» (nunca se pone solo, porque al ponerlo se cierran las issues abiertas cuya tarjeta está en la columna de hechas). Entonces:
- El estado de cada tarea es la columna de su tarjeta (sin la label `en progreso`); las demás columnas, como *Backlog*, cuentan como «Por hacer». Si la issue está cerrada, manda la issue.
- Las fechas de inicio y de fin y la prioridad van en sus campos de la tarjeta (sin la label `prioridad: …`). Una opción de prioridad que no es ninguna de las tres no cambia la de la tarea. Una tarjeta sin prioridad deja la tarea sin prioridad, y una tarea sin prioridad vacía el campo de su tarjeta (no le pone *P1*).
- Al enviar una tarea, si su issue no está en el tablero, se añade. Si el usuario no tiene permiso de escritura en el tablero (*Settings → Manage access*), la issue cambia igual y se avisa.
- Al sincronizar se leen todas las tarjetas; solo cuentan las de issues del repositorio del equipo.
- *Quitar el tablero* vuelve a las labels. El orden de las tarjetas no se sincroniza.
- Poner, guardar los campos y quitar el tablero vuelven a su sección (`/equipos/{id}/github#tablero`, ver `GitHubEquipoController.volverAlTablero`), y el mensaje (`mensajeTablero` / `errorTablero`) sale ahí: con el formulario de campos a la vista, junto a su botón *Guardar* («✓ Campos guardados»); si no, bajo el título de la sección.

| Tarea | Issue |
|---|---|
| Título y descripción | `title` y `body` (Markdown) |
| Por hacer / En progreso | abierta / abierta con la label `en progreso` |
| Hecha / Descartada | cerrada como *completed* / como *not planned* |
| Responsables | *assignees*, por el usuario de GitHub de cada miembro. Los *assignees* que no son del equipo salen como **@usuario** (con enlace a su perfil): tienen su columna en el reparto, marcada «No está en el equipo», y no se les pueden dar tareas desde la app, pero sí quitárselas (también en GitHub). Si esa persona entra después en el equipo con su GitHub en la app, en la siguiente sincronización pasa a ser responsable normal, sin cambiar nada en GitHub. Un responsable sin GitHub vinculado se queda solo en la app, con un aviso |
| Categorías | labels con el mismo nombre (las labels nuevas crean una categoría del equipo) |
| Hito | *milestone* |
| Destacada / prioridad | labels `destacada` y `prioridad: alta`, `media` o `baja` (sin la label, sin prioridad) |
| Creada por / creada en | autor y fecha de la issue (al importarla) |

Por dentro (paquete `madstodolist.github`):
- `GitHubApi` (`GitHubApiRest`): las llamadas a la API REST de GitHub (y a la GraphQL, para los tableros), con el cliente HTTP del login (`restTemplateOAuth`, con tiempos límite).
- `SincronizacionGitHub`: conectar, desconectar, enviar cambios, traer cambios (también `@Scheduled`, cada `app.github.sincronizar-cada`, por defecto `PT5M`) y subir tareas. Cada equipo se sincroniza de uno en uno (un candado por equipo). Cada tarea guarda el número de su issue, el `updated_at` de la issue la última vez que se vio, una huella (SHA-256) de sus campos tal como están en GitHub (si ya no coincide, tiene cambios sin enviar) y si tiene un envío pendiente.
- `SincronizacionGitHubInterceptor`: lo engancha a las rutas `/equipos/{id}/…` sin tocar los controladores: antes de un cambio comprueba que el usuario puede hacerlo; después envía a GitHub lo que ha cambiado y deja los avisos en `avisoGitHub`.
- `GitHubEquipoController`: la pestaña *GitHub* (`githubEquipo.html` y `desconectarGitHub.html`).

### Reparto de tareas del equipo

`GET /equipos/{id}/reparto` (solo miembros: 401 si no lo es, 404 si el equipo no existe) monta las columnas del tablero con `ColumnaReparto`. `POST /equipos/{id}/tareas/{idTarea}/responsable` cambia el responsable de la columna `desde` por `usuarioId` con `TareaService.cambiaResponsable` (vacíos: *Sin asignar*) y vuelve al reparto con los mismos filtros. `.../responsables/anadir` y `.../responsables/quitar` añaden o quitan uno (`usuarioId`). Las tres dejan en el flash el mensaje, la tarea y sus responsables de antes (`deshacerResponsableIds`), que el botón *Deshacer* envía a `POST .../responsables` (`usuarioIds`) para ponerlos tal cual. El arrastre lo hace `static/js/reparto.js`, que envía un formulario normal; sin JavaScript sigue funcionando el menú *Mover a…*, que es un formulario por tarjeta.
- La estrella es el fragmento `botonDestacada` de `fragments.html`: un formulario POST que envía el valor contrario al actual y, como campos ocultos, los filtros activos del listado, para volver a él igual.

### Volver a la pantalla de origen

Al guardar o cancelar un formulario, o tras una acción de una lista, se vuelve a la pantalla desde la que se abrió, con sus filtros: editar una tarea desde *Estados* vuelve a *Estados*, desde el *Cronograma* al cronograma y desde el *Calendario* al mismo mes.

- `UrlActualAdvice` (`@ControllerAdvice`) pone en el modelo de todas las páginas `urlActual`: su ruta con la query (p.ej. `/equipos/1/estados?hito=2`), sin el `volver` de la propia página para no encadenarlos.
- Los enlaces a un formulario añaden `volver=${urlActual}`. El GET guarda `Volver.seguro(volver, porDefecto)` en el modelo; la plantilla lo lleva en un campo oculto `volver` y su *Cancelar*/*Volver* apunta a él; el POST redirige con `Volver.redirige(volver, porDefecto)`. El destino por defecto es el de antes, así que sin `volver` todo funciona igual.
- Las acciones POST de una lista (expulsar, hacer líder, solicitudes, roles, *Cogerla*, *Subir a GitHub*, salir de un equipo…) mandan `volver=${urlActual}` en un campo oculto.
- `Volver.seguro` solo acepta rutas de la propia aplicación (empiezan por `/`, no por `//`, sin `\` ni caracteres de control); si no, usa el destino por defecto. Así nadie puede usar `volver` para mandar a otra web (redirección abierta).
- Formularios: tareas personales y de equipo (nueva, editar y descripción), editar equipo, unirse a un equipo privado, confirmar el borrado de un equipo, roles y las listas de categorías (su *Volver* lleva a la página desde la que se abrieron, también desde el menú). Al unirse a un equipo se entra en él, y al borrarlo se va a la lista de equipos.
- *Vincular GitHub* guarda el `volver` en la sesión (`OAuthController.ATRIBUTO_VOLVER_VINCULAR`), porque la vuelta de GitHub no lo trae: al terminar, bien o con error, se vuelve a la pestaña del equipo desde la que se pidió (por defecto, *Mi cuenta*).
- Si falla la validación al crear o editar una tarea de equipo, o al guardar una descripción, se vuelve a pintar el formulario con el error, lo escrito y su `volver`, en lugar de redirigir y perderlo (como ya hacían las tareas personales).

### Estadísticas

`EstadisticasController` atiende las dos páginas, en un controlador aparte para no mezclarlas con `EquipoController`:

- `GET /usuarios/{id}/estadisticas` (401 si no es el propio usuario, como el listado de tareas) usa `TareaService.estadisticasUsuario`, que cuenta las tareas de `allTareasUsuario(id)`: todas las personales y en todos los estados (las sobrecargas con `verCompletadas` ocultan las hechas y descartadas).
- `GET /equipos/{id}/estadisticas` (401 si no es miembro, 404 si el equipo no existe) usa `TareaService.estadisticasEquipo(idEquipo, idUsuarioLogeado)`, que cuenta `allTareasEquipo(id)` y devuelve un `EstadisticasEquipo`: el total (cada tarea una vez), una `EstadisticasMiembro` por miembro (usuario, si es el logeado y sus números; una tarea compartida cuenta en cada responsable) y las *Sin asignar*. *Sin asignar* sigue el criterio del reparto (`TareaData.isSinAsignar`): sin responsables ni en el equipo ni en GitHub. Una tarea cuyos únicos responsables son usuarios de GitHub que no son del equipo (`githubAjenos`) no es *Sin asignar*: en el reparto tiene su columna `@usuario`, pero aquí no tiene fila, así que cuenta en el total y en ningún miembro.
- `dto/EstadisticasTareas` cuenta `pendientes` (`TODO` + `IN_PROGRESS`), `hechas` (`DONE`) y `descartadas` (`DESCARTADA`). `getTotalContado()` es pendientes + hechas, `getPorcentajeHechas()` es hechas / total redondeado a entero (`Math.round`), `getPorcentajePendientes()` el resto hasta 100, para que la barra sume siempre 100, e `isVacia()` dice si el total es 0 (entonces no se divide y la vista muestra «No hay tareas»). No hay consultas nuevas: se cuenta en memoria.
- **Barras:** sin librerías de gráficas ni JavaScript. El fragmento `barraEstadisticas` de `fragments.html` pinta una `.progress-stacked` de Bootstrap 5.3 con dos segmentos (`text-bg-success` para las hechas, `text-bg-warning` para las pendientes). Cada uno lleva `role="progressbar"`, `aria-valuenow`, `aria-valuemin`, `aria-valuemax` y un `aria-label` («3 hechas de 10», con `choice` para el singular) y lleva su número dentro solo si ocupa el 15 % o más, porque `.progress-stacked` deja que el texto se salga. El color no es la única información: al lado van los números y el porcentaje, y `leyendaEstadisticas` explica los colores. Bootstrap no cambia `--bs-success` ni `--bs-warning` en modo oscuro, y `text-bg-*` pone el texto con contraste (blanco sobre verde, negro sobre amarillo), así que se ve igual en los dos modos sin colores propios.
- **Selector de vista:** `selectorVista` admite un parámetro opcional `urlEstadisticas`; si se pasa, sale la tercera opción *Estadísticas*. Lo pasan el listado y el calendario personales y la página de estadísticas (con `activa='estadisticas'`); las páginas de equipo no, así que su selector sigue siendo *Lista | Calendario*.
- **Fecha de completado:** `Tarea.completadaEn` (columna `completada_en`, puede ser `null`; también en `TareaData`) se calcula en `@PrePersist`/`@PreUpdate`, junto a `actualizadaEn`: si la tarea pasa a *Hecha* y no la tenía, toma la de `actualizadaEn`; si deja de estar *Hecha*, vuelve a `null`. Al sincronizar con GitHub, Hibernate puede vaciar los cambios (y llamar a `@PreUpdate`) antes de que `cambioDeGitHub(cuando)` ponga la fecha del issue, así que un indicador `@Transient` (`completadaAhora`) hace que esa fecha sustituya también a `completadaEn`. No se envía a GitHub ni forma parte de la huella de la sincronización, y `restauraTarea` (deshacer) la conserva. La migración 25 de `sql/schema-1.3.0-1.4.0.sql` crea la columna y, en las tareas ya hechas, le pone `actualizada_en`, que es aproximada.
- **Reloj:** `config/RelojConfig` define un bean `java.time.Clock` (`Clock.systemDefaultZone()`), y `TareaService` calcula «hoy» con `LocalDate.now(reloj)`. Los tests de las gráficas lo sustituyen por un reloj fijo (`@TestConfiguration` con un `@Bean @Primary`) en el miércoles 16/12/2026, así que las semanas y los vencimientos no dependen del día en que se ejecutan.
- **Cálculo de las gráficas:** `TareaService.graficasUsuario(id)` y `graficasEquipo(idEquipo, idUsuarioLogeado)` devuelven un `GraficasTareas` con las tareas de `allTareasUsuario` o `allTareasEquipo`, contadas en memoria. Pendiente es lo mismo que en la barra: ni hecha ni descartada (`Graficas.pendiente`).
  - `CargaPrioridad` (solo el equipo): una por miembro, en el orden de `estadisticasEquipo` y contando sus tareas como responsable, y otra de *Sin asignar* (`isSinAsignar`). Cuenta las pendientes de prioridad alta, media, baja y sin prioridad. El máximo es el de quien más tiene, y de él sale el ancho de cada barra.
  - `Vencimientos`: solo pendientes con `fechaFin`. Vencida si es anterior a hoy. Si no, cuenta en una de las 8 semanas que empiezan el lunes de esta (`Graficas.lunes`), o en *Más adelante* si es posterior. Un día de esta semana que ya ha pasado cuenta como vencida, no en la barra de la semana. Las pendientes sin fecha de fin se cuentan aparte.
  - `CategoriaPendientes`: una por categoría con pendientes (cuenta en cada categoría de la tarea), ordenadas de más a menos pendientes y después por nombre, y *Sin categoría* al final si tiene alguna.
  - `Antiguedad`: días naturales desde `creadaEn` hasta hoy: menos de 7, de 7 a 30 y más de 30.
  - `Evolucion`: 8 `SemanaEvolucion` de lunes a domingo, la última la actual. Las creadas se cuentan por `creadaEn`, en cualquier estado; las hechas, por `completadaEn`. `getJson()` da los datos para la gráfica.
- **Gráficas con CSS:** los fragmentos de `graficasEstadisticas.html` (`graficaCarga`, `graficaVencimientos`, `graficaCategorias` y `graficaAntiguedad`) pintan barras horizontales con `.progress` de Bootstrap (`filaGrafica`), cada una con `role="progressbar"`, `aria-valuenow`/`min`/`max` y un `aria-label` («Casa: 2 pendientes»), y con el número al lado. La carga usa una `.progress-stacked` con un segmento por prioridad, coloreado con `PrioridadTareaEnum.getHex()` y con su leyenda. Las categorías usan `ColorCategoriaEnum.getHex()`; el resto, clases de Bootstrap (`bg-primary`, `bg-secondary`, `text-danger-emphasis` para las vencidas), así que el texto nunca lleva colores fijos. Cada gráfica es una `<section>` con su `<h2>`. La página personal no tiene la de carga.
- **Evolución con Chart.js:** `graficaEvolucion` pone un resumen visible («Del 26/10 al 20/12: 2 creadas y 1 hecha.») y un `<canvas role="img">` con un `aria-label` que lo repite. Los datos van en el atributo `data-evolucion` (el JSON de `Evolucion.getJson()`) y los textos traducidos en `data-texto-*`. `static/js/estadisticas.js` la pinta como gráfica de líneas y lee los colores de las variables CSS de Bootstrap al pintar: `--bs-body-color` para las creadas, `--bs-success` (o `--bs-success-text-emphasis` en modo oscuro) para las hechas, y `--bs-border-color` para la rejilla. Como el color no es lo único que las distingue, las creadas van a trazos y con cuadrados y las hechas en línea continua y con triángulos. `tema.js` lanza el evento `tema:cambiado` al cambiar de modo, y `estadisticas.js` repinta la gráfica con los colores nuevos. Sin animación si el sistema pide reducir el movimiento. El contenedor del canvas empieza con `hidden` y lo muestra el script, así que sin JavaScript solo se ven el resumen y la tabla de *Ver datos* (`<details>`).
- **Chart.js:** la versión 4.6.3 (UMD minificada) está copiada en `static/js/vendor/chart.umd.min.js`, sin cambios y comprobada con el `sha512` que publica npm, junto a su licencia MIT (`static/js/vendor/chart.js.LICENSE.md`). No se usa ningún CDN: el fragmento `scriptsGraficas` la carga, después de los scripts comunes, solo en las dos páginas de estadísticas. El fichero acaba con un comentario `sourceMappingURL` a un `.map` que no está copiado, así que las herramientas de desarrollo del navegador avisan de que no lo encuentran; la app no lo necesita.

### Idiomas

La aplicación está en español (por defecto) y en inglés, con el soporte de idiomas de Spring (`MessageSource` y `LocaleResolver`).

- **Ficheros de mensajes:** `src/main/resources/messages.properties` tiene los textos en español y `messages_en.properties`, los mismos en inglés, con las mismas claves (agrupadas por página: `menu.*`, `login.*`, `cuenta.*`, `lista.*`, `calendario.*`…). En `application.properties`, `spring.messages.fallback-to-system-locale=false` evita que, en un servidor con el sistema en inglés, el español acabe leyendo `messages_en.properties`. También están ahí los errores de validación de los formularios (`Email.registroData.eMail`…).
- **Dónde se guarda el idioma:** `WebConfig` define un `CookieLocaleResolver` con la cookie `idioma` (un año). Sin cookie, o con un valor que no es `es` ni `en`, el idioma es siempre el español, nunca el del navegador; por eso los tests que no envían la cookie ven la aplicación en español. Para probar en inglés, los tests envían `.cookie(new Cookie("idioma", "en"))` (con `.locale(...)` no basta, porque el idioma sale de la cookie).
- **Selector:** el fragmento `selectorIdioma` de `fragments.html` («ES · EN») está junto a `botonTema` en el menú y en el login y el registro. Cada enlace lleva `lang`, `hreflang` y un `title` en su propio idioma («Español» / «English»), y el activo, `aria-current="true"`. Va a `GET /idioma/{codigo}` (`IdiomaController`), que cambia el idioma con el `LocaleResolver` y redirige a la página del `Referer` solo si es de la propia aplicación (solo la ruta y la query, nunca otro host); si no, a `/`.
- **Plantillas:** todas tienen `<html th:lang="${#locale.language}">` y leen los textos con `#{clave}` o `#{clave(${argumento})}`. Los valores de los enums (`EstadoTareaEnum`, `PrioridadTareaEnum`, `RecurrenciaTareaEnum` y `ColorCategoriaEnum`) tienen claves `enum.<Enum>.<VALOR>` y se leen con `#{${'enum.EstadoTareaEnum.' + estado.name()}}`. `getDescripcion()` no cambia, porque lo usan la sincronización con GitHub y los tests (`EnumsTraducidosTest` comprueba que el texto en español es el mismo). Lo que necesita JavaScript llega por atributos `data-`: `tema.js` recibe «Cambiar a modo claro/oscuro» en `data-texto-claro` y `data-texto-oscuro`, y las confirmaciones de borrar, en `data-confirmar` y `data-confirmar-boton`. Los textos que escriben los propios scripts (el contador de la selección en lote, el aviso de «Título cambiado» con Deshacer, el botón de ver la contraseña, las pestañas Escribir / Vista previa de la descripción, el error al marcar una subtarea…) los pone el fragmento `javascript` en `window.TEXTOS` (claves `js.*`, con `th:inline="javascript"`), y los scripts los leen con `texto('js.lote.varias', n)`, que sustituye `{0}`, `{1}`…
- **Textos de los controladores:** los mensajes flash y los atributos `error`, `mensaje` y `aviso` salen del componente `config/Mensajes`, que envuelve el `MessageSource` y el idioma de la petición (`LocaleContextHolder.getLocale()`): `mensajes.texto("tarea.creada")` o, con argumentos, `mensajes.texto("tarea.deshacer.recuperada", titulo)`.
- **Errores de los servicios:** `TareaServiceException`, `UsuarioServiceException`, `CategoriaServiceException`, `EquipoServiceException`, `RolEquipoServiceException`, `SolicitudEquipoServiceException` y `HitoServiceException`, y también `OAuthException` (entrar con GitHub o Google) y `TokensGitHubException` (vincular GitHub), heredan de `ExcepcionConCodigo`, que puede llevar el código del mensaje y sus argumentos: `throw new UsuarioServiceException("usuario.error.emailRegistrado", args(email))`. Su `getMessage()` es siempre el texto en español de `messages.properties` (`Mensajes.enEspanyol`, sin depender del idioma del sistema), así que los tests de los servicios siguen igual. El controlador muestra `mensajes.error(e)`: la traducción si la excepción tiene código y, si no, `getMessage()` tal cual. Los argumentos se pasan a texto para que un id no salga como «12.345».
- **Fuera de las plantillas:** `CalendarioMes` recibe el idioma para el nombre del mes («Diciembre de 2026» / «December 2026»), igual que `AgendaDias` para la fecha y los grupos de Hoy («Sábado, 12 de diciembre» / «Saturday, December 12», «Mañana» / «Tomorrow»), las columnas de Estados y del reparto (`ColumnaEstado`, `ColumnaReparto`) y el aviso del límite de tareas en progreso (`EquipoService.avisoLimiteEnProgreso(id, idioma)`). `TiempoRelativo` («hace 3 días» / «3 days ago») y `EntornoInfo` (la base de datos de la página Acerca de, «H2 en memoria» / «In-memory H2») usan el de la petición; `EntornoInfo`, fuera de una petición, el español. Todos leen los textos con `Mensajes.enIdioma`. El interceptor de la sincronización con GitHub usa `Mensajes` para su error («Vincula tu cuenta de GitHub…») y su aviso cuando no se pueden enviar los cambios. La paleta Ctrl/⌘+K (`/buscar.json`) devuelve los nombres de las páginas y el estado de las tareas en el idioma de la petición, y al duplicar una tarea el título nuevo es «Copia de …» / «Copy of …».
- **Textos con HTML:** dos textos de la pestaña GitHub llevan `<code>` o `<em>` y se muestran con `th:utext`. Solo vale para mensajes nuestros sin datos del usuario; si el texto lleva datos (un nombre, un enlace), se parte en varias claves alrededor del dato.
- **Qué no se traduce:** lo que escriben los usuarios, lo que se envía a GitHub (labels como `en progreso` o `prioridad: alta`, textos de issues y milestones), el código de error que devuelve GitHub al entrar o vincular (`bad_verification_code`), los mensajes de log, este README y los datos de prueba.
- **Limitación conocida: errores de la API de GitHub durante la sincronización.** Los avisos y errores que salen de `SincronizacionGitHub` y `GitHubApiRest` (p.ej. «No se ha podido enviar «X» a GitHub (…). Se reintentará en la próxima sincronización», «Nadie del equipo tiene su GitHub vinculado» o los errores al conectar un repositorio o un tablero) siguen en español en los dos idiomas. Esos mensajes se construyen anidados en varios niveles dentro de la sincronización (el error de la API se envuelve en `SincronizacionGitHubException`, que a su vez se junta con otros avisos en el interceptor o en `GitHubEquipoController`), y traducirlos obligaría a pasar códigos y argumentos por todas esas capas. En inglés, el texto de la app que los rodea sí se traduce: p.ej. «Could not send the changes to GitHub (…)», con el motivo en español entre paréntesis.

**Cómo añadir un texto nuevo:**

1. Elige una clave del grupo de la página (p.ej. `lista.miTexto`) y añádela a **los dos** ficheros, `messages.properties` y `messages_en.properties`. Si falta en uno, o se deja vacía, falla `MensajesParidadTest`.
2. En la plantilla, `th:text="#{lista.miTexto}"`; en un controlador, `mensajes.texto("lista.miTexto")`; en un servicio, `throw new XServiceException("clave", args(...))`.
3. Si el texto lleva argumentos (`{0}`) y un apóstrofo, escribe el apóstrofo doble (`''`), porque se formatea con `MessageFormat`. Los números que vayan como argumento, pásalos como texto para que no salgan con separador de miles.
4. Añade un test en inglés que envíe la cookie `idioma=en`.

### Autenticación y autorización

- Al hacer login, `UsuarioService.login` comprueba el email, la contraseña y si el usuario está bloqueado. Con GitHub o Google, el usuario lo elige `UsuarioService.loginExterno` (ver [Iniciar sesión con GitHub y Google](#iniciar-sesión-con-github-y-google)). Si todo es correcto, `ManagerUserSession` guarda el id del usuario en la sesión HTTP.
- Cada controlador comprueba el usuario de la sesión antes de atender la petición:
  - En las páginas de tareas y de su descripción, el usuario logeado debe ser el dueño de las tareas. Si no lo es, se devuelve 401.
  - En `/registrados`, `/registrados/{id}` y las acciones de bloqueo, el usuario logeado debe ser el administrador. Si no hay nadie logeado, se devuelve 401. Si el usuario no es administrador, se devuelve 401 con el mensaje "No tienes permisos suficientes para acceder a esta página".
  - En `/equipos/nuevo`, `/equipos/{id}/unirse` y `/equipos/{id}/salir` basta con estar logeado; en las rutas de edición y eliminación de equipos el usuario logeado debe ser el administrador. En ambos casos, sin sesión se devuelve 401.
  - Las tareas y las categorías de un equipo solo las ven y las gestionan sus miembros. Si el usuario logeado no es miembro, se devuelve 401; si el equipo, la tarea o la categoría no existen, 404.
  - En `/usuarios/{id}/categorias` el usuario logeado debe ser el dueño de las categorías, y para borrar una categoría (`/categorias/{id}/borrar`) tiene que ser suya o de un equipo del que es miembro. Si no, se devuelve 401.
- El administrador es redirigido al listado de usuarios al hacer login. El resto de usuarios empieza en su vista *Hoy* (`/usuarios/{id}/hoy`). Lo mismo ocurre justo después de registrarse, porque el registro deja al usuario logeado, y al entrar con GitHub o Google (`LoginController.paginaInicial`). La raíz `/` lleva a esa misma página si hay sesión, y al login si no.
- Páginas de error propias en `templates/error`, sin mostrar el código: `401.html` (sin permiso), `404.html` (no existe), `4xx.html` (otras peticiones incorrectas) y `5xx.html` (fallo del servidor, «Algo ha ido mal», sin el mensaje ni la traza de la excepción). Las prueba `PaginasErrorTest` con un servidor real, porque MockMvc no pasa por ellas.

### Rutas principales

| Ruta | Descripción |
|---|---|
| `GET/POST /login`, `GET /logout` | Login y logout |
| `GET/POST /registro` | Registro de usuarios |
| `GET /login/{github\|google}`, `GET /login/{github\|google}/callback` | Entrar con GitHub o Google (404 si el proveedor no está configurado) |
| `GET /about` | Página "acerca de" (versión y fecha de release) |
| `GET /idioma/{es\|en}` | Cambiar el idioma (cookie `idioma`) y volver a la página anterior, solo si es de la propia aplicación; si no, a `/`. Con otro código no cambia nada |
| `GET /usuarios/{id}/tareas?categoria={idCategoria}&destacadas=true&estado={estado}&buscar={texto}` | Listado de tareas del usuario, opcionalmente filtrado por categoría, solo con las destacadas, por estado (`TODO`, `IN_PROGRESS` o `DONE`) y por un texto del título o del comentario |
| `GET /usuarios/{id}/hoy` | Vista *Hoy*: pendientes personales y de equipo asignadas, en Vencidas, Hoy, Mañana y Próximos 7 días (solo el propio usuario) |
| `GET /buscar.json?q={texto}` | Resultados de la paleta Ctrl/⌘+K en JSON (`tipo`, `titulo`, `detalle`, `url`): páginas, equipos del usuario y sus tareas; sin `q`, solo las páginas (401 sin sesión) |
| `GET /usuarios/{id}/calendario?mes={aaaa-mm}` | Calendario mensual de las tareas personales con fechas (sin `mes`, el actual) |
| `POST /tareas/{id}/fechas/mover`, `POST /equipos/{id}/tareas/{idTarea}/fechas/mover` | Mover las fechas de una tarea `dias` días (arrastrarla en el calendario); vuelve a `volver` |
| `GET /usuarios/{id}/estadisticas` | Estadísticas de las tareas personales: hechas, pendientes y descartadas, vencimientos, pendientes por categoría, antigüedad y evolución semanal (solo el propio usuario) |
| `GET/POST /usuarios/{id}/tareas/nueva` | Crear tarea |
| `GET/POST /tareas/{id}/editar`, `DELETE /tareas/{id}` | Editar y borrar tarea |
| `GET /tareas/{id}?editar=descripcion&volver={url}` | Detalle de la tarea, de solo lectura, con su descripción en Markdown; con `editar=descripcion`, el formulario para añadirla o editarla |
| `POST /tareas/{id}/descripcion`, `DELETE /tareas/{id}/descripcion` | Guardar (añadir o sustituir) y borrar la descripción de la tarea |
| `POST /tareas/{id}/titulo`, `POST /equipos/{id}/tareas/{idTarea}/titulo` | Cambiar solo el título (`titulo`), desde la lista. Con la cabecera `X-Requested-With` responde 200 con el título guardado o 400 con el motivo (vacío, demasiado largo); si no, vuelve a `volver` con el aviso |
| `POST /tareas/{id}/subtareas/{n}`, `POST /equipos/{id}/tareas/{idTarea}/subtareas/{n}` | Marcar (`hecha=true`) o desmarcar la subtarea número *n* (desde 0) de la descripción. Con la cabecera `X-Requested-With` responde 204; si no, vuelve al detalle. 404 si no hay tantas casillas |
| `POST /tareas/{id}/estado` | Cambiar el estado de la tarea; con `volver` (desde *Hoy*), vuelve allí |
| `POST /tareas/{id}/destacada` | Destacar la tarea o quitarle la marca (`destacada=true/false`); con `categoria`, `destacadas`, `completadas`, `filtroEstado` y `buscar` vuelve al listado con esos filtros; con `volver`, a esa página |
| `GET/POST /usuarios/{id}/categorias` | Listar y crear las categorías del usuario |
| `GET/POST /equipos/{id}/categorias` | Listar y crear las categorías del equipo (solo miembros) |
| `POST /categorias/{id}/borrar` | Borrar una categoría (sus tareas se quedan sin categoría) |
| `GET /registrados` | Listado de usuarios (solo administrador). `buscar` filtra por nombre o email, sin distinguir mayúsculas ni tildes (`UsuarioService.buscarUsuarios`, con `Textos.normaliza`) |
| `GET /registrados/{id}` | Descripción de un usuario (solo administrador) |
| `POST /registrados/{id}/bloquear`, `POST /registrados/{id}/habilitar` | Bloquear o habilitar a un usuario (solo administrador) |
| `GET /cuenta` | Datos del usuario logeado |
| `GET/POST /cuenta/editar` | Editar el perfil del usuario logeado |
| `GET/POST /cuenta/contrasena` | Cambiar la contraseña del usuario logeado, o crearla si entró con GitHub o Google y no tiene |
| `GET /equipos` | Listado de equipos. `buscar` filtra por nombre, sin distinguir mayúsculas ni tildes (`EquipoService.buscarEquipos`, con `Textos.normaliza`, el mismo que el buscador de tareas), y `mios=true` deja solo los del usuario |
| `GET /equipos/{id}?categoria={idCategoria}&destacadas=true&estado={estado}&buscar={texto}` | Detalle de un equipo, sus miembros y sus tareas, opcionalmente filtradas por categoría, solo con las destacadas, por estado y por un texto del título o del comentario |
| `GET /equipos/{id}/calendario?mes={aaaa-mm}` | Calendario mensual de las tareas del equipo con fechas (solo miembros; sin `mes`, el actual) |
| `GET/POST /equipos/nuevo` | Crear equipo (el creador queda como miembro) |
| `POST /equipos/{id}/unirse`, `POST /equipos/{id}/salir` | Unirse a un equipo o salir de él |
| `GET/POST /equipos/{id}/editar` | Cambiar el nombre, la privacidad y el límite de tareas en progreso (`limiteEnProgreso`, vacío: sin límite) de un equipo (solo administrador) |
| `GET /equipos/{id}/eliminar` | Aviso antes de eliminar un equipo que tiene tareas (solo administrador) |
| `POST /equipos/{id}/eliminar` | Eliminar un equipo (solo administrador). Si tiene tareas, hace falta `confirmar=true`; sin él se redirige al aviso y no se borra nada |
| `GET/POST /equipos/{id}/tareas/nueva` | Crear una tarea del equipo, con responsables (`responsableIds`) y categorías opcionales (solo miembros) |
| `GET /equipos/{id}/tareas/{idTarea}?volver={url}` | Detalle de una tarea del equipo, de solo lectura, con *Editar* y *Duplicar* (solo miembros; 404 si la tarea es de otro equipo) |
| `GET/POST /equipos/{id}/tareas/{idTarea}/editar` | Editar el título, los responsables y las categorías de una tarea del equipo (solo miembros) |
| `POST /equipos/{id}/tareas/{idTarea}/borrar` | Borrar una tarea del equipo y volver a `volver` (por defecto, *Estados*) con el aviso para deshacer (solo miembros) |
| `POST /equipos/{id}/tareas/{idTarea}/asignarme` | Apuntarse a una tarea del equipo, sin quitar a sus otros responsables (solo miembros) |
| `POST /equipos/{id}/tareas/{idTarea}/responsable` | En el reparto, cambiar el responsable de la columna `desde` por `usuarioId` (vacíos: *Sin asignar*), dejando a los demás (solo miembros) |
| `POST /equipos/{id}/tareas/{idTarea}/responsables/anadir` y `.../quitar` | Añadir o quitar un responsable (`usuarioId`) de una tarea del equipo (solo miembros) |
| `POST /equipos/{id}/tareas/{idTarea}/responsables` | Poner exactamente estos responsables (`usuarioIds`, ninguno: sin asignar); lo usa *Deshacer* (solo miembros) |
| `GET /equipos/{id}/estados` | Pestaña *Estados* del equipo, con una columna por estado; filtros `responsable`, `categoria`, `hito`, `destacadas` y `descartadas` (solo miembros) |
| `POST /equipos/{id}/tareas/{idTarea}/mover` | Cambiar el estado de una tarea desde el tablero (`estado`) y, con `ordenar=true`, ponerla justo detrás de `despuesDe` (vacío: la primera de su columna; sin `estado`, en la misma). Vuelve al tablero con los mismos filtros y deja en el flash el estado y la tarea que tenía delante, para *Deshacer* (solo miembros) |
| `GET /equipos/{id}/cronograma` | Pestaña *Cronograma* del equipo: ocho semanas desde el lunes de `desde` (por defecto, de hace dos semanas), con `agrupar=responsable` o `agrupar=hito` y los mismos filtros que el tablero (solo miembros) |
| `GET /cuenta/github/vincular` | Vincular GitHub para sincronizar: lleva a GitHub, que vuelve por `/login/github/callback` (404 sin `APP_CLAVE_CIFRADO`) |
| `POST /cuenta/github/desvincular` | Borrar el token de GitHub del usuario logeado |
| `GET /equipos/{id}/github` | Pestaña GitHub del equipo: conectar o, si ya lo está, su repositorio (solo miembros; 404 sin `APP_CLAVE_CIFRADO`) |
| `POST /equipos/{id}/github/conectar` | Conectar el equipo a un repositorio (`repo`) e importar sus issues |
| `POST /equipos/{id}/github/sincronizar` | Sincronizar ahora |
| `GET/POST /equipos/{id}/github/desconectar` | Confirmar y desconectar (borra las tareas sincronizadas) |
| `POST /equipos/{id}/github/subir/{idTarea}` | Crear la issue de una tarea que solo estaba en la app |
| `POST /equipos/{id}/github/subir-hito/{idHito}` | Crear el milestone de un hito que solo estaba en la app |
| `POST /equipos/{id}/github/tablero` | Poner el tablero de GitHub Projects (`url`) y emparejar sus campos por nombre |
| `POST /equipos/{id}/github/tablero/campos` | Elegir el campo y las opciones del estado, las fechas y la prioridad |
| `POST /equipos/{id}/github/tablero/quitar` | Quitar el tablero |
| `GET /equipos/{id}/hitos` | Pestaña *Hitos* del equipo, con el progreso de cada uno (solo miembros) |
| `POST /equipos/{id}/hitos/nuevo` | Crear un hito (`nombre`, y opcionales `fechaLimite` y `descripcion`) (solo miembros) |
| `GET/POST /equipos/{id}/hitos/{idHito}/editar` | Editar un hito (solo miembros; 404 si el hito no es de ese equipo) |
| `POST /equipos/{id}/hitos/{idHito}/cerrado` | Cerrar (`cerrado=true`) o reabrir un hito (solo miembros) |
| `POST /equipos/{id}/hitos/{idHito}/borrar` | Borrar un hito; sus tareas se quedan sin hito (solo miembros) |
| `GET /equipos/{id}/estadisticas` | Pestaña *Estadísticas* del equipo: barra de todo el equipo, una por miembro y *Sin asignar*, y las gráficas de carga por miembro y prioridad, vencimientos, categorías, antigüedad y evolución (solo miembros) |
| `POST /equipos/{id}/tareas/{idTarea}/destacada` | Destacar una tarea del equipo o quitarle la marca, como en las tareas personales (solo miembros) |
| `POST /equipos/{id}/tareas/{idTarea}/estado` | Cambiar el estado de una tarea del equipo (parámetro `estado`: `TODO`, `IN_PROGRESS` o `DONE`) y volver al detalle del equipo con los mismos filtros, o a `volver` si viene (solo miembros; 404 si la tarea no es de ese equipo) |

### Vistas

Las plantillas Thymeleaf están en `src/main/resources/templates`. `fragments.html` contiene los fragmentos comunes: la cabecera (que aplica el modo claro u oscuro guardado antes de pintar la página), la barra de menú de Bootstrap 5.3, el botón de modo claro/oscuro y los scripts. La interfaz usa Bootstrap 5.3.3 sin jQuery (`static/js/bootstrap.bundle.min.js`), cuyo modo oscuro se activa con el atributo `data-bs-theme` de `<html>`; `static/js/tema.js` gestiona el botón y `static/css/app.css` tiene los pocos ajustes propios. La gráfica de evolución de las estadísticas usa Chart.js 4.6.3 (licencia MIT), copiada en `static/js/vendor/` con su licencia; ver [Estadísticas](#estadísticas). Los CSS y JS se sirven con un hash de su contenido en la URL (`spring.web.resources.chain.strategy.content` en `application.properties`), así que al cambiarlos el navegador descarga la versión nueva en vez de usar la de su caché. La barra cambia según haya o no un usuario logeado, y el enlace *Usuarios* solo se muestra al administrador. Los botones *Editar* y *Eliminar* de los equipos también son solo para el administrador. La estrella de las tareas destacadas usa los iconos `star` y `star-fill` de Bootstrap Icons (fragmentos `iconoEstrella` e `iconoEstrellaLlena`). `listaCategorias.html` se usa tanto para *Mis categorías* como para las categorías de un equipo: el controlador le pasa el título y las URL de crear y de volver.

Accesibilidad: el menú (`fragments :: menu`) empieza con un enlace *Saltar al contenido* que solo se ve al tabular y lleva a la zona principal de la página: el primer contenedor tras el menú, con `id="contenido" role="main"`. Así, con el teclado o con un lector de pantalla no hay que recorrer todo el menú en cada página. Lo comprueba `SaltarAlContenidoWebTest`.

El título de la pestaña del navegador (`fragments :: head (titulo)`) lleva delante el nombre del equipo o de la tarea, para distinguir varias pestañas abiertas aunque se corten: «Proyecto Web · Estados», «Proyecto Web · Miembros», «Crear la API · Editar», «Lavar coche · Tarea»…

Migas de pan: los formularios y la página de una tarea empiezan con la ruta hasta ellos (`<nav class="migas" aria-label="Migas de pan">`, el *breadcrumb* de Bootstrap). Cada paso se puede pulsar y el último, la página actual, lleva `aria-current="page"`:
- tareas personales: «Mis tareas › Nueva tarea», «Mis tareas › Editar tarea» y «Mis tareas › {título}»;
- tareas de equipo: «Equipos › {equipo} › Nueva tarea / Editar tarea», donde el equipo lleva a su *Estados*;
- hitos: «Equipos › {equipo} › Hitos › Editar hito»;
- roles: «Equipos › {equipo} › Nuevo rol / Editar rol», donde el equipo lleva a *Miembros*.

En el móvil, las migas pasan a otra línea si no caben y un título largo se parte.

Límites de longitud: los títulos y nombres (tareas, equipos, categorías, hitos, roles y el nombre del usuario) tienen como mucho 255 caracteres, lo que cabe en su columna. Las descripciones de tareas y de hitos tienen como mucho 10000. Los campos no dejan escribir más (`maxlength`) y, si aun así llega un texto más largo, el servicio lanza su excepción con un mensaje («El título de la tarea no puede tener más de 255 caracteres»), que el formulario muestra en lugar de dar un error 500. En los formularios de tareas se comprueba antes de crear o modificar nada (`TareaService.compruebaTextos`), para no dejar la tarea a medias. Los límites están en `Textos.MAX_NOMBRE` y `Textos.MAX_DESCRIPCION`.

Los formularios para crear algo (tarea personal o de equipo, equipo y rol), el login y el registro se abren con el cursor en su primer campo (`autofocus`), para escribir sin hacer clic. Los de editar no lo llevan.

`static/js/interfaz.js` (cargado en `fragments :: javascript`, así que está en todas las páginas) añade ayudas que no necesitan tocar cada plantilla:

- **Ver la contraseña**: junto a cada campo de contraseña (login, registro, *Cambiar contraseña*, contraseñas de equipo) pone un botón con un ojo que la muestra u oculta (`aria-pressed`, «Mostrar contraseña» / «Ocultar contraseña»). Al enviar el formulario vuelve a ocultarla.
- **Fechas coherentes**: en los formularios de tareas, el selector de la fecha de fin no deja elegir días anteriores a la de inicio (`min`, que ya viene puesto al editar). Si se cambia el inicio y la fecha de fin queda antes, el navegador lo avisa al enviar (`setCustomValidity`), sin borrar lo escrito. El servidor lo sigue comprobando.
- **Cambios sin guardar**: si en un formulario se ha escrito algo (texto, fechas, números o una descripción con un valor distinto del inicial) y se sale de la página sin guardarlo, el navegador pregunta antes (`beforeunload`). Al enviar el formulario no pregunta. Los desplegables y las casillas no cuentan, porque muchos formularios de una sola acción se envían solos al cambiarlos. Un formulario con `data-sin-aviso` queda fuera (el login).
- **Avisos flotantes**: el mensaje de éxito de la acción anterior («Tarea creada correctamente», «Perfil modificado correctamente»…) ya no es una alerta verde distinta en cada página. Es un aviso común, `.aviso-flotante`, en el fragmento `fragments :: javascript`, así que sale igual en todas las páginas. Va abajo en el centro (en el móvil, encima de la barra de pestañas), con el mismo aspecto que los avisos con *Deshacer*, y `interfaz.js` lo cierra solo a los 5 segundos, esperando si el ratón o el foco están encima. Si a la vez está el aviso de *Deshacer* un borrado, sube para no taparlo. *Estados* y *Reparto* no lo usan porque ya muestran el mensaje en su propio aviso, con *Deshacer* el movimiento; la condición mira `#execInfo.processedTemplateName`. Los errores y las advertencias (`aviso`, p. ej. de GitHub) siguen como alertas fijas en la página, porque hay que leerlas y actuar.
- **Contador de caracteres**: debajo de las descripciones (tareas y hitos, `textarea[data-contador]`) se ve «123 / 10000», que se pinta de color de aviso al pasar del 90 %.
- **Confirmaciones**: borrar, expulsar, ceder el liderazgo o salir de un equipo preguntan antes en una ventana de la app (`#modalConfirmar`, en `fragments :: javascript`) y no con el `confirm()` del navegador. El botón rojo dice lo que hace (*Eliminar equipo*, *Expulsar*, *Borrar hito*…). Los formularios la piden con `data-confirmar` (la pregunta) y `data-confirmar-boton` (el texto del botón). Los borrados que se hacen con `fetch` usan `confirmar(texto, boton)`, que devuelve una promesa. El foco empieza en *Cancelar* y Esc cancela. Al aceptar se vuelve a enviar el formulario, así que sale el indicador de carga.
- **Atajos de teclado**: <kbd>n</kbd> abre *Nueva tarea* (en *Equipos*, *Crear equipo*), Ctrl/⌘+<kbd>K</kbd> abre la paleta para buscar en toda la app, <kbd>/</kbd> lleva al buscador de la página, <kbd>F2</kbd> cambia el título de la tarea que tiene el foco (en *Mis tareas*, *Estados* y *Reparto*) y <kbd>?</kbd> abre la ayuda con todos (`#modalAtajos`, también en el menú de usuario, *Atajos de teclado*). Se suman a Ctrl+Z / ⌘+Z, que deshace (`deshacer.js`). Los destinos se marcan en las plantillas con `data-atajo="nueva"` y `data-atajo="buscar"`. No actúan con Ctrl, ⌘ o Alt pulsados, mientras se escribe en un campo ni con una ventana abierta.
- **Paleta para buscar en toda la app** (Ctrl+K / ⌘+K, `paleta.js`): una ventana con un cuadro que busca, mientras se escribe y sin distinguir mayúsculas ni tildes, en las páginas principales (*Hoy*, *Mis tareas*, *Destacadas*, *Calendario*, *Equipos*, *Mis categorías*, *Cuenta* y, para el administrador, *Usuarios*), en los equipos del usuario y en sus tareas, personales y de esos equipos (las pendientes primero; como mucho 20 resultados). Cada resultado dice qué es («Proyecto Web · En progreso», «Mis tareas · Por hacer»). Las flechas mueven el resultado activo, Enter lo abre y Esc cierra; es un *combobox* con `aria-activedescendant`. Se abre también desde el botón *Buscar…* del menú, que en el móvil es una lupa en la barra superior y abre la paleta a pantalla completa. Ctrl/⌘+K funciona aunque se esté escribiendo en un campo. Los resultados los da `GET /buscar.json?q=` (`PaletaController`, solo con sesión). <kbd>/</kbd> sigue llevando al buscador de la propia página.

## Enlaces

- [Tablero Trello](https://trello.com/b/fCOcYYIh/todolist-grupal-mads)
- [Tablero GitHub](https://github.com/users/jpv49-ua/projects/9/views/1)
- [Repositorio GitHub](https://github.com/jpv49-ua/todolist-equipo-06)
- [App en internet](https://todolist-equipo-06.onrender.com/)
