# CommandFlow · SmartHome

Proyecto integrador de **Lenguajes y Autómatas II** (opción 1: **SmartHome**).

Aplicación web con una consola donde se escriben instrucciones de un lenguaje propio, por ejemplo `ENCENDER led1` o `SI temperatura > 30 ENTONCES ENCENDER ventilador1`. Cada instrucción pasa por un pipeline de compilador completo y se ejecuta en una máquina virtual que actualiza una casa simulada.

```
texto → Lexer → Parser → AST → Análisis semántico → IR → Optimizador → Máquina virtual → PostgreSQL / SMTP / interfaz
```

**Tecnologías:** Java 21 · Maven · servidor HTTP del JDK (sin frameworks) · PostgreSQL (JDBC) · Mailpit (SMTP de pruebas) · Docker Compose · JUnit 5.

## Equipo

| Rol | Integrante | Módulo | Rama |
|---|---|---|---|
| Líder técnico | _(completar)_ | `CommandFlowEngine`, `Main`, arquitectura e integración | `feature/integracion` |
| Frontend | _(completar)_ | `index.html` | `feature/frontend` |
| Backend | _(completar)_ | `web/`, persistencia, cliente SMTP | `feature/backend` |
| Lenguaje | _(completar)_ | `lexer/`, `parser/` | `feature/lexer-parser` |
| Semántico | _(completar)_ | `semantic/`, `ir/` | `feature/semantic` |
| Ejecución y DevOps | _(completar)_ | `optimizer/`, máquina virtual, pruebas, Docker | `feature/executor-docker` |

## Instalación y ejecución (Docker)

La aplicación se ejecuta únicamente con Docker. No hace falta instalar Java, Maven ni PostgreSQL.

**Requisitos:** [Git](https://git-scm.com) y [Docker Desktop](https://www.docker.com/products/docker-desktop/) abierto (debe decir *Engine running*).

```bash
git clone https://github.com/JCarlos423/Proyecto_automatas.git
cd Proyecto_automatas
docker compose up --build
```

La primera construcción tarda unos minutos: descarga las imágenes, compila el proyecto y ejecuta las 42 pruebas automatizadas. Si alguna prueba falla, la construcción se detiene.

Cuando termine, abre:

| Servicio | Dirección |
|---|---|
| Aplicación (consola y panel de dispositivos) | http://localhost:8080 |
| Bandeja de correos de prueba (Mailpit) | http://localhost:8025 |

Se levantan tres contenedores:

| Servicio | Imagen | Función |
|---|---|---|
| `backend` | construida con el `Dockerfile` | API REST, interfaz web, pipeline del lenguaje y máquina virtual |
| `postgres` | `postgres:16-alpine` | Persistencia de dispositivos e historial |
| `mailpit` | `axllent/mailpit` | Servidor SMTP de pruebas |

Los datos de conexión (`DB_URL`, `SMTP_HOST`, etc.) ya vienen configurados en `docker-compose.yml`.

### Comandos útiles

| Acción | Comando |
|---|---|
| Detener (conserva los datos) | `Ctrl + C`, o en otra terminal `docker compose down` |
| Volver a iniciar | `docker compose up` |
| Borrar también la base de datos | `docker compose down -v` |
| Reconstruir tras cambiar código | `docker compose up --build` |
| Ver los registros de la aplicación | `docker compose logs backend` |
| Restablecer los dispositivos | Botón **Restablecer la casa** en la interfaz |

### Problemas frecuentes

| Problema | Solución |
|---|---|
| `failed to connect to the docker API` | Docker Desktop no está abierto. Ábrelo y espera a *Engine running* |
| `port is already allocated` | Otro programa usa el puerto 8080 u 8025. Ciérralo o cambia el puerto izquierdo en `docker-compose.yml` (por ejemplo `"9090:8080"`) |
| `no such host` o descargas muy lentas | Problema de red o DNS. Cambia de red e intenta de nuevo |
| La página muestra datos antiguos | Recarga con `Ctrl + F5` |

### Ejecutar las pruebas por separado

Las pruebas ya se ejecutan al construir la imagen. Para verlas en pantalla, desde la carpeta del proyecto:

```powershell
# Windows (PowerShell)
docker run --rm -v "${PWD}:/app" -w /app maven:3.9-eclipse-temurin-21 mvn test
```

```bash
# Linux / macOS
docker run --rm -v "$(pwd):/app" -w /app maven:3.9-eclipse-temurin-21 mvn test
```

Debe terminar con `Tests run: 42, Failures: 0, Errors: 0` y `BUILD SUCCESS`.

## Cómo probarlo

En la consola de la página escribe una o varias instrucciones, una por línea, y presiona **Ejecutar** (o `Ctrl + Enter`). La consola se vacía después de cada ejecución.

```
ENCENDER led1
SI temperatura > 25 ENTONCES ENCENDER ventilador1
ENVIAR CORREO A "usuario@ejemplo.com" MENSAJE "Hola, esta es una prueba"
```

Resultado esperado: `led1` se enciende, el ventilador gira (la temperatura inicial es 28) y el correo aparece en Mailpit (http://localhost:8025).

Las pestañas bajo la consola muestran cada fase: salida, tokens, AST, análisis semántico, código intermedio (generado y optimizado) e historial.

Un programa se valida por completo antes de ejecutarse: si una línea tiene error, no se ejecuta ninguna. Para ver los errores, prueba una instrucción por vez: `ENCENDER led1@` (léxico), `ENCENDER` (sintáctico), `ENCENDER alarma1` o `ENCENDER dispositivo99` (semánticos).

## 1. Lenguaje

| Instrucción | Ejemplo | Efecto |
|---|---|---|
| `ENCENDER` / `APAGAR` | `ENCENDER led1` | LED y ventilador |
| `ACTIVAR` / `DESACTIVAR` | `DESACTIVAR alarma1` | Alarma |
| `ABRIR` / `CERRAR` | `ABRIR puerta_principal` | Puerta |
| `AJUSTAR` | `AJUSTAR temperatura A 33` | Fija el valor de un sensor |
| `CONSULTAR` | `CONSULTAR led1` | Devuelve el estado |
| `LISTAR DISPOSITIVOS` | | Lista dispositivos y estados |
| `NOTIFICAR` | `NOTIFICAR "Alarma activada"` | Registra una notificación |
| `ENVIAR CORREO` | `ENVIAR CORREO A "a@b.com" MENSAJE "Hola"` | Envía por SMTP de pruebas |
| `SI … ENTONCES …` | `SI led1 == ENCENDIDO ENTONCES APAGAR led1` | Condicional (acción simple, sin anidar) |

Una instrucción por línea; se ejecutan en secuencia. `#` inicia un comentario. Las palabras reservadas y los estados no distinguen mayúsculas; los identificadores de dispositivo sí. No se implementó `REPETIR`, que el documento del proyecto marca como no obligatorio.

### Gramática formal (EBNF)

```ebnf
programa      = { SALTO_LINEA } , instruccion , { SALTO_LINEA , { SALTO_LINEA } , instruccion } , { SALTO_LINEA } ;
instruccion   = simple | condicional ;
simple        = control | consultar | listar | ajustar | notificar | enviar_correo ;

control       = ( "ENCENDER" | "APAGAR" | "ACTIVAR" | "DESACTIVAR" | "ABRIR" | "CERRAR" ) , IDENT ;
consultar     = "CONSULTAR" , IDENT ;
listar        = "LISTAR" , "DISPOSITIVOS" ;
ajustar       = "AJUSTAR" , IDENT , "A" , NUMERO ;
notificar     = "NOTIFICAR" , CADENA ;
enviar_correo = "ENVIAR" , "CORREO" , "A" , CADENA , "MENSAJE" , CADENA ;

condicional   = "SI" , condicion , "ENTONCES" , simple ;
condicion     = IDENT , OP_REL , ( ESTADO | NUMERO ) ;
OP_REL        = "==" | "!=" | ">" | "<" | ">=" | "<=" ;
```

La gramática es LL(1): el primer token decide la producción, por eso `Parser` es un descenso recursivo con un método por producción.

### Tokens (analizador léxico)

| Token | Patrón |
|---|---|
| Palabras reservadas | `ENCENDER APAGAR ACTIVAR DESACTIVAR CONSULTAR ABRIR CERRAR AJUSTAR LISTAR DISPOSITIVOS NOTIFICAR ENVIAR CORREO A MENSAJE SI ENTONCES` |
| `ESTADO` | `ENCENDIDO APAGADO ACTIVADA DESACTIVADA ABIERTA CERRADA` |
| `IDENT` | `[A-Za-z_][A-Za-z0-9_]*` |
| `NUMBER` | `-?[0-9]+(\.[0-9]+)?` |
| `STRING` | `"` cualquier carácter salvo `"` y salto de línea `"` |
| Operadores | `==` `!=` `>` `<` `>=` `<=` |
| `NEWLINE`, `EOF` | separador de instrucciones y fin del texto |

Errores léxicos: carácter no reconocido (`ENCENDER led1@` → `Carácter '@' no reconocido.`), cadena sin cerrar y `=` suelto. Cada error indica línea y columna.

### AST

Registros Java `sealed` en `Ast.java`: `DeviceCommand`, `ListDevices`, `Notify`, `SendEmail`, `SetValue` e `If(Condition, Stmt)`. La instrucción `SI led1 == ENCENDIDO ENTONCES APAGAR led1` produce:

```
PROGRAMA
  SI
    CONDICIÓN
      ==
        led1
        ENCENDIDO
    ACCIÓN
      APAGAR
        led1
```

## 2. Análisis semántico

### Tabla de símbolos (`SymbolTable`)

| Identificador | Tipo | Estado inicial | Operaciones permitidas |
|---|---|---|---|
| `led1` | LED | APAGADO | ENCENDER, APAGAR, CONSULTAR |
| `led2` | LED | ENCENDIDO | ENCENDER, APAGAR, CONSULTAR |
| `luz_sala` | LED | APAGADO | ENCENDER, APAGAR, CONSULTAR |
| `ventilador1` | VENTILADOR | APAGADO | ENCENDER, APAGAR, CONSULTAR |
| `alarma1` | ALARMA | ACTIVADA | ACTIVAR, DESACTIVAR, CONSULTAR |
| `puerta_principal` | PUERTA | CERRADA | ABRIR, CERRAR, CONSULTAR |
| `temperatura` | SENSOR | 28 | AJUSTAR, CONSULTAR |

### Validaciones (`SemanticAnalyzer`)

1. El dispositivo existe: `ENCENDER dispositivo99` ⇒ *El dispositivo 'dispositivo99' no existe.*
2. La operación es compatible con el tipo: `ENCENDER alarma1` ⇒ *'alarma1' es de tipo ALARMA y no admite ENCENDER.*
3. Comprobación de tipos en condiciones: un sensor solo se compara con números; los demás dispositivos, con estados válidos para su tipo y solo con `==` o `!=`. Por ejemplo, `SI temperatura == ENCENDIDO …` y `SI led1 > 5 …` son errores semánticos.
4. El destinatario del correo cumple la estructura `usuario@dominio.tld` y el mensaje no está vacío.

Todo el programa se valida antes de ejecutarse: si hay un error, no se ejecuta ninguna instrucción.

### Acciones semánticas

Cada instrucción válida produce su representación estructurada (se muestra en la pestaña *Semántico*):

```json
{ "tipo": "CONTROL_DISPOSITIVO", "operacion": "ENCENDER", "dispositivo": "led1" }
```

## 3. Código intermedio (IR)

| Instrucción | Descripción |
|---|---|
| `GET_STATE d [REPORT]` | Carga el estado de `d` en el acumulador (`REPORT` lo muestra al usuario: es `CONSULTAR`) |
| `SET_STATE d v` | Asigna el valor o estado `v` a `d` (idempotente) |
| `COMPARE op v` | Bandera ← (acumulador `op` `v`) |
| `JUMP_IF_FALSE L` / `L:` | Salto condicional y etiqueta |
| `NOTIFY "m"` | Registra una notificación |
| `SEND_EMAIL "a" "m"` | Delega en el servicio de correo |
| `LIST_DEVICES` | Lista dispositivos |
| `HALT` | Fin |

`SI temperatura > 25 ENTONCES ENCENDER ventilador1` se traduce a:

```
GET_STATE temperatura
COMPARE > 25
JUMP_IF_FALSE L1
SET_STATE ventilador1 ENCENDIDO
L1:
```

## 4. Optimizaciones (`Optimizer`)

Operan sobre **bloques básicos**. Son *barreras* (se olvida todo lo conocido) las etiquetas, los saltos, `GET_STATE`, `COMPARE`, `NOTIFY`, `SEND_EMAIL` y `LIST_DEVICES`. Nada se elimina ni se mueve a través de una barrera.

| # | Optimización | Antes | Después |
|---|---|---|---|
| 1 | Eliminación de instrucciones redundantes | `SET_STATE led1 ENCENDIDO` ×2 | una sola |
| 2 | Eliminación de asignaciones sobrescritas | `SET_STATE led1 ENCENDIDO` / `SET_STATE led1 APAGADO` | solo `APAGADO` |

**Por qué conservan el comportamiento:**

- `SET_STATE` es una asignación idempotente: repetirla no cambia el estado ni produce otros efectos (optimización 1).
- En esta máquina virtual un estado intermedio sobrescrito no es observable: el historial registra una entrada por programa ejecutado (no una por cada cambio de estado) y los dispositivos se persisten al terminar. Si en el futuro se registrara cada cambio como evento, la optimización 2 dejaría de ser válida y habría que desactivarla (la interfaz tiene un interruptor para ello).
- Si hay una lectura (`GET_STATE`) o una notificación entre las dos asignaciones, el estado intermedio sí sería observable, por eso esas instrucciones son barreras.
- `SEND_EMAIL` y `NOTIFY` nunca se eliminan ni se reordenan.
- La prueba `OptimizerTest.lasOptimizacionesConservanElComportamiento` ejecuta varios programas con y sin optimización y compara estados finales, correos enviados y notificaciones.

## 5. Máquina virtual (`VirtualMachine`)

Ejecuta el IR con un acumulador, una bandera y un contador de programa. Para `SET_STATE`: identifica la operación → obtiene el dispositivo → valida el estado solicitado → actualiza → guarda el resultado (mensaje y persistencia) → notifica a la interfaz.

`SEND_EMAIL` se delega a `EmailService` (`SmtpEmailService`, cliente SMTP propio con MIME base64/UTF-8). Hay un límite de 10 000 pasos como protección.

El lenguaje se procesa en `CommandFlowEngine` y la máquina virtual solo recibe código intermedio, así que añadir comandos no obliga a rediseñar la arquitectura.

## 6. Modelo de base de datos (PostgreSQL)

```sql
devices   (id VARCHAR(60) PK, type VARCHAR(20), state VARCHAR(40), updated_at TIMESTAMP)
event_log (id SERIAL PK, kind VARCHAR(30), detail TEXT, ok BOOLEAN, created_at TIMESTAMP)
```

Las tablas se crean solas al arrancar. El estado de los dispositivos sobrevive a los reinicios gracias al volumen `pgdata`.

## 7. API REST

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/api/execute?optimize=true\|false` | Cuerpo: texto del programa. Devuelve el resultado de cada fase |
| GET | `/api/devices` | Dispositivos y estados |
| GET | `/api/history` | Últimas 50 operaciones |
| POST | `/api/reset` | Estado inicial y borrado del historial |

## 8. Pruebas automatizadas

42 pruebas con JUnit 5: `LexerTest`, `ParserTest`, `EngineTest` (los 13 escenarios obligatorios, condiciones numéricas, puertas, historial y fallo de SMTP), `OptimizerTest` (incluida la equivalencia con y sin optimización) y `SmtpEmailServiceTest` (servidor SMTP falso). Para ejecutarlas, ver *Ejecutar las pruebas por separado*.

| Escenario del documento | Resultado esperado | Prueba |
|---|---|---|
| `ENCENDER led1` / `APAGAR led1` | LED encendido / apagado | `encenderLed`, `apagarLed` |
| `ACTIVAR` / `DESACTIVAR alarma1` | Alarma activada / desactivada | `activarYDesactivarAlarma` |
| `CONSULTAR led1`, `LISTAR DISPOSITIVOS` | Estado / lista | `consultarDevuelveEstadoActual`, `listarDispositivos` |
| `ENCENDER dispositivo99` | Error semántico | `dispositivoInexistenteEsErrorSemantico` |
| `ENCENDER alarma1` | Operación incompatible | `operacionIncompatibleEsErrorSemantico` |
| `ENCENDER` / `ENCENDER led1@` | Error sintáctico / léxico | `faltaIdentificadorEsErrorSintactico`, `caracterInvalidoEsErrorLexico` |
| `NOTIFICAR "Prueba"` | Notificación registrada | `notificarRegistraNotificacion` |
| `ENVIAR CORREO A …` | Correo visible en el SMTP de pruebas | `enviarCorreoLlegaAlServidorSmtp` (y comprobación manual en Mailpit) |
| `SI led1 == ENCENDIDO ENTONCES APAGAR led1` | Ejecución condicional | `condicionalSeEjecutaCuandoSeCumple` |

## 9. Estructura del repositorio

```
Dockerfile
docker-compose.yml
pom.xml
src/main/java/com/commandflow/
  lexer/      TokenType, Token, Lexer
  parser/     Ast, Parser
  semantic/   DeviceType, Device, SymbolTable, SemanticAnalyzer
  ir/         OpCode, IrInstruction, IrGenerator
  optimizer/  Optimizer
  vm/         VirtualMachine, ExecutionResult, EmailService, SmtpEmailService,
              DeviceRepository, InMemoryRepository, JdbcRepository
  web/        WebServer, Json
  CommandFlowEngine.java, CommandFlowException.java, Main.java
src/main/resources/web/index.html
src/test/java/com/commandflow/    pruebas JUnit 5
```

## 10. Decisiones de tecnología

El documento permite tecnologías equivalentes si se justifican:

- **Java + Maven en lugar de Python/FastAPI:** decisión del equipo. Java 21 aporta `sealed` y *pattern matching*, ideales para el AST.
- **Servidor HTTP del JDK en lugar de Spring:** el núcleo no tiene dependencias; el único driver externo es el de PostgreSQL.
- **HTML y JavaScript simples en lugar de React:** la interfaz es una sola página servida por el backend, lo que simplifica el despliegue (un contenedor menos). El servicio `frontend` recomendado se fusiona con `backend`; la API REST queda lista para un frontend aparte.
- **Cliente SMTP propio:** evita la dependencia de Jakarta Mail y deja visible el protocolo.

## 11. Organización del trabajo (Git y Kanban)

- **Ramas:** `main` (versión entregable), `develop` (integración) y una rama por rol: `feature/lexer-parser`, `feature/semantic`, `feature/executor-docker`, `feature/backend`, `feature/integracion` y `feature/frontend`.
- **Flujo:** cada integrante trabajó en su rama, hizo commits descriptivos y abrió un Pull Request hacia `develop`. Otro integrante lo revisó y lo aprobó antes de unirlo con *Merge pull request* (sin *Squash*, para conservar el historial de cada persona). Al final, `develop` se integró a `main`.
- **Kanban:** tablero en GitHub Projects con las columnas *Por hacer*, *En progreso*, *En revisión* y *Hecho*. Cada tarjeta es un Issue con descripción, responsable y criterios de aceptación, ligado al Pull Request correspondiente.
