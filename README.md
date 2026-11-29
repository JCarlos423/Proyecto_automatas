# CommandFlow · SmartHome

Proyecto integrador de **Lenguajes y Autómatas II** — opción 1 (**SmartHome**).
Aplicación web con una consola donde se escriben instrucciones de un lenguaje propio
(`ENCENDER led1`, `SI temperatura > 30 ENTONCES ENCENDER ventilador1`, …). Cada instrucción pasa por un
pipeline de compilador completo y se ejecuta en una máquina virtual que actualiza una casa simulada.

```
texto → Lexer → Parser → AST → Análisis semántico → IR → Optimizador → Máquina virtual → PostgreSQL / SMTP / UI
```

**Stack:** Java 21 · Maven · JDK `HttpServer` (sin frameworks) · PostgreSQL (JDBC) · Mailpit (SMTP de pruebas) · Docker Compose · JUnit 5.

## Ejecución

### Con Docker (recomendado)
```bash
docker compose up --build
```
- Aplicación: <http://localhost:8080>
- Bandeja de correos de prueba (Mailpit): <http://localhost:8025>

### Sin Docker
```bash
mvn package                 # compila, ejecuta las pruebas y genera target/commandflow.jar
java -jar target/commandflow.jar
```
Sin variables de entorno el estado se guarda en memoria y el correo intenta `localhost:1025`
(puedes levantar solo Mailpit con `docker run -p 1025:1025 -p 8025:8025 axllent/mailpit`).

| Variable | Por defecto | Uso |
|---|---|---|
| `PORT` | `8080` | Puerto HTTP |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | — | PostgreSQL. Sin `DB_URL` se usa memoria |
| `SMTP_HOST`, `SMTP_PORT` | `localhost`, `1025` | Servidor SMTP de pruebas |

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
| `ENVIAR CORREO` | `ENVIAR CORREO A "a@b.com" MENSAJE "Hola"` | Envía vía SMTP de pruebas |
| `SI … ENTONCES …` | `SI led1 == ENCENDIDO ENTONCES APAGAR led1` | Condicional (acción simple, sin anidar) |

Una instrucción por línea; se ejecutan en secuencia. `#` inicia un comentario. Palabras reservadas y estados no
distinguen mayúsculas; los identificadores de dispositivo sí. **No** se implementó `REPETIR` (es opcional en el documento).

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

La gramática es LL(1): el primer token decide la producción, por eso `Parser` es un descenso recursivo
con un método por producción.

### Tokens (analizador léxico)

| Token | Patrón |
|---|---|
| Palabras reservadas | `ENCENDER APAGAR ACTIVAR DESACTIVAR CONSULTAR ABRIR CERRAR AJUSTAR LISTAR DISPOSITIVOS NOTIFICAR ENVIAR CORREO A MENSAJE SI ENTONCES` |
| `ESTADO` | `ENCENDIDO APAGADO ACTIVADA DESACTIVADA ABIERTA CERRADA` |
| `IDENT` | `[A-Za-z_][A-Za-z0-9_]*` |
| `NUMBER` | `-?[0-9]+(\.[0-9]+)?` |
| `STRING` | `"` cualquier carácter salvo `"` y salto de línea `"` |
| Operadores | `== != > < >= <=` |
| `NEWLINE`, `EOF` | separador de instrucciones / fin |

Errores léxicos: carácter no reconocido (`ENCENDER led1@` → `Carácter '@' no reconocido.`), cadena sin cerrar, `=` suelto.
Cada error indica línea y columna.

### AST

Registros Java `sealed` en `Ast.java`: `DeviceCommand`, `ListDevices`, `Notify`, `SendEmail`, `SetValue`, `If(Condition, Stmt)`.
`SI led1 == ENCENDIDO ENTONCES APAGAR led1` produce:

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
1. El dispositivo existe → `ENCENDER dispositivo99` ⇒ *El dispositivo 'dispositivo99' no existe.*
2. La operación es compatible con el tipo → `ENCENDER alarma1` ⇒ *'alarma1' es de tipo ALARMA y no admite ENCENDER.*
3. Comprobación de tipos en condiciones: un sensor solo se compara con números; los demás con estados válidos para su tipo
   y solo con `==`/`!=`. (`SI temperatura == ENCENDIDO …` y `SI led1 > 5 …` son errores semánticos.)
4. El destinatario del correo cumple la estructura `usuario@dominio.tld` y el mensaje no está vacío.

Todo el programa se valida **antes** de ejecutar: si hay un error, no se ejecuta ninguna instrucción.

### Acciones semánticas
Cada instrucción válida produce su representación estructurada (se muestra en la pestaña *Semántico*):
```json
{ "tipo": "CONTROL_DISPOSITIVO", "operacion": "ENCENDER", "dispositivo": "led1" }
```

## 3. Código intermedio (IR)

| Instrucción | Descripción |
|---|---|
| `GET_STATE d [REPORT]` | Carga el estado de `d` en el acumulador (`REPORT` lo muestra al usuario: `CONSULTAR`) |
| `SET_STATE d v` | Asigna el valor/estado `v` a `d` (idempotente) |
| `COMPARE op v` | Bandera ← (acumulador `op` `v`) |
| `JUMP_IF_FALSE L` / `L:` | Salto condicional y etiqueta |
| `NOTIFY "m"` | Registra una notificación |
| `SEND_EMAIL "a" "m"` | Delega en el servicio de correo |
| `LIST_DEVICES` | Lista dispositivos |
| `HALT` | Fin |

`SI temperatura > 25 ENTONCES ENCENDER ventilador1` →
```
GET_STATE temperatura
COMPARE > 25
JUMP_IF_FALSE L1
SET_STATE ventilador1 ENCENDIDO
L1:
```

## 4. Optimizaciones (`Optimizer`)

Operan sobre **bloques básicos**. Son *barreras* (se limpia todo lo conocido) las etiquetas, saltos, `GET_STATE`, `COMPARE`,
`NOTIFY`, `SEND_EMAIL` y `LIST_DEVICES`. Nada se elimina ni se mueve a través de una barrera.

| # | Optimización | Antes | Después |
|---|---|---|---|
| 1 | Eliminación de instrucciones redundantes | `SET_STATE led1 ENCENDIDO` ×2 | una sola |
| 2 | Eliminación de asignaciones sobrescritas | `SET_STATE led1 ENCENDIDO` / `SET_STATE led1 APAGADO` | solo `APAGADO` |

**Por qué conservan el comportamiento**
- `SET_STATE` es una **asignación idempotente**: repetirla no cambia el estado ni produce otros efectos (opt. 1).
- En esta VM un estado intermedio sobrescrito **no es observable**: el historial registra una entrada por *programa ejecutado*
  (no una por cada cambio de estado) y los dispositivos se persisten al terminar. Si en el futuro se registrara cada cambio
  como evento, la opt. 2 dejaría de ser válida y habría que desactivarla (la interfaz tiene un interruptor para ello).
- Si hay una lectura (`GET_STATE`) o una notificación entre las dos asignaciones, el estado intermedio sí sería observable,
  por eso esas instrucciones son barreras.
- `SEND_EMAIL` y `NOTIFY` jamás se eliminan ni se reordenan.
- La prueba `OptimizerTest.lasOptimizacionesConservanElComportamiento` ejecuta varios programas con y sin optimización y compara
  estados finales, correos enviados y notificaciones.

## 5. Máquina virtual (`VirtualMachine`)

Ejecuta el IR con un acumulador, una bandera y un contador de programa. Para `SET_STATE`: identifica la operación → obtiene el
dispositivo → valida el estado solicitado → actualiza → guarda el resultado (mensaje + persistencia) → notifica a la interfaz.
`SEND_EMAIL` se delega a `EmailService` (`SmtpEmailService`, cliente SMTP propio con MIME base64/UTF-8).
Hay un límite de 10 000 pasos como protección. El lenguaje se procesa en `CommandFlowEngine`; la VM solo recibe IR, así que añadir
comandos no obliga a rediseñar la arquitectura.

## 6. Modelo de base de datos (PostgreSQL)

```sql
devices   (id VARCHAR(60) PK, type VARCHAR(20), state VARCHAR(40), updated_at TIMESTAMP)
event_log (id SERIAL PK, kind VARCHAR(30), detail TEXT, ok BOOLEAN, created_at TIMESTAMP)
```
Las tablas se crean solas al arrancar. El estado de los dispositivos sobrevive a los reinicios (volumen `pgdata`).

## 7. API REST

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/api/execute?optimize=true\|false` | Cuerpo: texto del programa. Devuelve el resultado de cada fase |
| GET | `/api/devices` | Dispositivos y estados |
| GET | `/api/history` | Últimas 50 operaciones |
| POST | `/api/reset` | Estado inicial + borra historial |

## 8. Pruebas

```bash
mvn test
```
42 pruebas: `LexerTest`, `ParserTest`, `EngineTest` (los 13 escenarios obligatorios + condiciones numéricas, puertas, historial,
fallo SMTP), `OptimizerTest` (incluida la equivalencia con/sin optimización) y `SmtpEmailServiceTest` (servidor SMTP falso).

| Escenario del documento | Resultado esperado | Prueba |
|---|---|---|
| `ENCENDER led1` / `APAGAR led1` | LED encendido / apagado | `encenderLed`, `apagarLed` |
| `ACTIVAR` / `DESACTIVAR alarma1` | Alarma activada / desactivada | `activarYDesactivarAlarma` |
| `CONSULTAR led1`, `LISTAR DISPOSITIVOS` | Estado / lista | `consultarDevuelveEstadoActual`, `listarDispositivos` |
| `ENCENDER dispositivo99` | Error semántico | `dispositivoInexistenteEsErrorSemantico` |
| `ENCENDER alarma1` | Operación incompatible | `operacionIncompatibleEsErrorSemantico` |
| `ENCENDER` / `ENCENDER led1@` | Error sintáctico / léxico | `faltaIdentificadorEsErrorSintactico`, `caracterInvalidoEsErrorLexico` |
| `NOTIFICAR "Prueba"` | Notificación registrada | `notificarRegistraNotificacion` |
| `ENVIAR CORREO A …` | Correo visible en SMTP de pruebas | `enviarCorreoLlegaAlServidorSmtp` (+ Mailpit manual) |
| `SI led1 == ENCENDIDO ENTONCES APAGAR led1` | Ejecución condicional | `condicionalSeEjecutaCuandoSeCumple` |

## 9. Estructura del repositorio

```
src/main/java/com/commandflow/
  lexer/      TokenType, Token, Lexer
  parser/     Ast, Parser
  semantic/   DeviceType, Device, SymbolTable, SemanticAnalyzer
  ir/         OpCode, IrInstruction, IrGenerator
  optimizer/  Optimizer
  vm/         VirtualMachine, EmailService, SmtpEmailService, DeviceRepository (InMemory / Jdbc)
  web/        WebServer, Json
  CommandFlowEngine.java   Main.java
src/main/resources/web/index.html
src/test/java/com/commandflow/   pruebas JUnit 5
```

## 10. Decisiones de tecnología (equivalencias que el documento permite justificar)

- **Java + Maven en lugar de Python/FastAPI:** requisito del equipo; Java 21 aporta `sealed` + *pattern matching*, ideal para el AST.
- **Servidor HTTP del JDK en lugar de Spring:** cero dependencias en el núcleo; el único driver externo es el de PostgreSQL.
- **HTML + JavaScript simple en lugar de React:** la interfaz es una sola página servida por el backend, lo que simplifica el despliegue
  (un contenedor menos). El servicio `frontend` recomendado se fusiona con `backend`; si el curso exige React, la API REST ya está lista.
- **Cliente SMTP propio:** evita la dependencia de Jakarta Mail y deja visible el protocolo.

## 11. Git y Kanban (sugerencia de trabajo en equipo)

Ramas: `main`, `develop`, `feature/lexer`, `feature/parser`, `feature/semantic`, `feature/executor`, `feature/frontend`, `feature/docker`;
Pull Requests con revisión de otro integrante. Tablero con columnas *Por hacer · En progreso · En revisión · Hecho*; cada tarjeta con
descripción, responsable y criterios de aceptación. Roles por módulo: lenguaje (`lexer/`, `parser/`), semántico (`semantic/`, `ir/`),
ejecución y DevOps (`optimizer/`, `vm/`, Docker, pruebas), backend (`web/`, persistencia), frontend (`index.html`), líder técnico (`CommandFlowEngine`).
