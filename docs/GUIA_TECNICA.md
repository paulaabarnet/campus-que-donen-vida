# Guia tècnica

Plataforma per organitzar una competició solidària de donació de sang entre universitats. Cada estudiant representa la seva universitat; la primera donació validada de cada curs suma a la classificació col·lectiva.

## Estat actual

| Part | Estat |
|---|---|
| Frontend (`web/`) | Interfície funcional. Amb `adapter: "auto"` (per defecte) parla amb l'API quan la serveix el backend, i si no hi ha servidor funciona sola en mode demostració, amb dades al `localStorage`. |
| Backend (`server/`) | Spring Boot amb Java 25, JPA/Hibernate, Spring Security, Flyway i PostgreSQL. |
| Comptes al servidor | Registre d'estudiants, login, sessió, logout i alta controlada del primer administrador. |
| Base de dades | Comptes, perfils, universitats, punts, campanyes i donacions; esquema versionat amb Flyway. |
| Donacions al servidor | `POST /api/donacions`: validació immediata amb codi TOTP del punt, interval de 2 mesos i límit d'intents. `validar.html` s'ha eliminat. |
| Lectures al servidor | Classificació, estadístiques, campanyes, punts, perfil de l'estudiant i previsió de punts, calculats a partir de les donacions. |
| Administració | Estadístiques de gestió i creació/activació de campanyes (`GET /api/estadistiques`, `/api/campanyes`). |
| Comptes | Recuperació de contrasenya per correu (Mailpit en local), edició del perfil, canvi de contrasenya, exportació i eliminació del compte. |
| Gestió | Persones registrades (cerca, fitxa, CSV) i gestió d'universitats, visibles. Es poden amagar a `config.js` (`funcions`). |
| Pendent | QR i generador real del codi als punts. |

**Comptes per entrar:** consulta [CREDENCIALS.md](../CREDENCIALS.md). Hi ha un compte de personal i un de donant, compartits per tot l'equip; funcionen sense servidor i amb el servidor arrencat amb `server\demo.ps1`. Fora del perfil `demo`, l'administrador real es crea amb `ProvisionAdmin`. Les dades fictícies del navegador no es migren a PostgreSQL.

La proposta anterior de Node.js + SQLite queda substituïda per **Java + Spring Boot + PostgreSQL**.

## Estructura

```text
campus-que-donen-vida/
├── web/                         Frontend HTML, CSS i JavaScript existent
├── server/
│   ├── pom.xml                  Dependències i construcció Maven
│   ├── mvnw, mvnw.cmd, .mvn/    Maven Wrapper
│   ├── compose.yaml             PostgreSQL local d'aquest projecte
│   └── src/
│       ├── main/
│       │   ├── java/cat/campusvida/
│       │   │   ├── api/          Controladors REST
│       │   │   ├── application/  Serveis, DTO i mapejadors
│       │   │   ├── domain/       Entitats JPA i regles de negoci
│       │   │   ├── persistence/  Repositoris Spring Data JPA
│       │   │   ├── configuration/ Configuració de seguretat
│       │   │   └── bootstrap/    Comanda interactiva del primer administrador
│       │   └── resources/
│       │       └── application.properties
│       └── test/java/            Proves HTTP i d'arrencada amb PostgreSQL
├── docs/
│   ├── API.md                   Contracte implementat i funcionalitats pendents
│   └── ARCHITECTURE.md          Decisions i ordre d'implementació
└── README.md
```

Les antigues carpetes buides preparades per a Node s'han retirat. PostgreSQL desa les dades en un volum Docker; no hi ha cap fitxer SQLite al projecte.

## Demo de la presentació

**La manera més segura:** obre `web/index.html` amb doble clic (Chrome o Edge). No cal Docker, Java ni internet: la web funciona en mode demostració amb 169 persones fictícies, i hi ha totes les parts, la del donant i la del personal.

1. Inici → Classificació → Campanyes → On donar.
2. «Entrar o registrar-se» → «Entra com a donant de prova» (en Nil, de TecnoCampus; vegeu [CREDENCIALS.md](../CREDENCIALS.md)). També pots crear un compte nou, per exemple de la UAO, que és l'última.
3. A «Donar sang», l'enllaç «Demostració: obre el codi del punt» obre `codi-exemple.html` en una altra pestanya; copia el codi i registra la donació. Sumarà 20 punts (campanya de novembre ×2) i la universitat pujarà a la classificació.
4. «Sortir» → «Accés del personal» → «Entra com a personal de prova»: estadístiques, campanyes, persones (cerca, fitxa, CSV, retirar donacions) i universitats. Retirant la donació de la fitxa, la persona pot tornar a donar al moment.

L'enllaç «Reinicia les dades de demostració» del peu de pàgina ho torna tot a l'estat inicial. Fes-lo abans de començar.

### Amb el servidor real

Fes doble clic a **`demo.cmd`**, a l'arrel del projecte (per entrar-hi des d'altres dispositius, vegeu més avall). Si Docker Desktop no està obert, l'script l'obre i l'espera; si hi ha un error, la finestra no es tanca fins que prems Enter. També es pot llançar des d'un terminal, des de l'arrel:

```powershell
powershell -ExecutionPolicy Bypass -File server\demo.ps1
```

L'script busca un JDK 25 o posterior (també als JDK descarregats per WebStorm a `~/.jdks`), arrenca PostgreSQL i Mailpit, aixeca el backend amb el perfil `demo` (que omple una base de dades buida amb 169 persones i les seves donacions, seguint les regles reals) i obre el navegador. `-Reinicia` esborra la base de dades i la torna a omplir.

- Accés ràpid amb els botons «Entra com a…» o amb els comptes de [CREDENCIALS.md](../CREDENCIALS.md). Si la base de dades és d'una versió anterior (comptes `anna@demo.cat`), executa una vegada l'script amb `-Reinicia`.
- Per fer una donació en directe, obre `http://localhost:8081/codi-exemple.html` en una altra pestanya per veure el codi del punt. La primera donació del curs suma punts amb la campanya activa. Per repetir-la, el personal la retira des de «Persones» i la persona pot tornar a donar al moment.
- La recuperació de contrasenya envia el correu de debò: es veu a http://localhost:8025.
- **Pla B:** si Docker o Java fallen, obre `web/index.html` amb doble clic (vegeu més amunt).
- Fes-ho una vegada abans, amb internet, perquè Docker i Maven descarreguin el que necessiten.

El perfil `demo` crea comptes amb contrasenyes públiques: no el facis servir mai en producció.

### Connectar-se des d'altres dispositius

Un ordinador fa de servidor amb `demo.cmd` i la resta (ordinadors o mòbils de la **mateixa xarxa**) hi entren amb el navegador. Tothom veu les mateixes dades.

1. A l'ordinador servidor, executa una vegada `demo.cmd -ObreXarxa`: obre el port 8081 al firewall de Windows (només per a xarxes privades) i demana permís d'administrador.
2. La xarxa ha d'estar marcada com a **privada** a Windows (Configuració → Xarxa i Internet → propietats de la xarxa). Si és pública, `demo.cmd` ho avisa.
3. En arrencar, `demo.cmd` mostra les adreces per als altres, per exemple `http://192.168.1.35:8081`.

El codi del punt (`codi-exemple.html`) funciona en qualsevol dispositiu: amb el servidor, el codi el dona `GET /api/demo/codi/{id}`, que només existeix amb el perfil `demo`. Els correus de Mailpit només es veuen a l'ordinador servidor. Moltes xarxes d'universitat (eduroam) no deixen connectar dispositius entre ells; en aquest cas, feu servir el punt d'accés d'un mòbil.

## Executar només el frontend

Des de l'arrel:

```powershell
cd web
python -m http.server 8080
```

Obre [http://localhost:8080](http://localhost:8080). No necessita Java ni PostgreSQL: la web no hi troba l'API i passa sola al mode demostració.

Els comptes són els de [CREDENCIALS.md](../CREDENCIALS.md). Només existeixen al navegador i les dades són fictícies.

## Executar el backend i servir la web

Requisits: **JDK 25 o posterior** i **Docker amb el motor actiu**. Maven es descarrega mitjançant el Wrapper; no cal instal·lar-lo globalment.

Des de l'arrel, en PowerShell:

```powershell
cd server
docker compose up -d --wait
.\mvnw.cmd spring-boot:run
```

En Linux/macOS, utilitza `sh mvnw` en lloc de `.\mvnw.cmd`.

- Web: [http://localhost:8081](http://localhost:8081).
- Comprovació HTTP: [http://localhost:8081/api/health](http://localhost:8081/api/health).
- PostgreSQL local: `localhost:55432`, base i usuari `campus_vida`.
- Correus enviats (Mailpit): [http://localhost:8025](http://localhost:8025).
- Contrasenya de desenvolupament: `campus_vida_local`.
- Compose identifica aquest projecte com a `campus-vida` i utilitza un volum propi.

El backend serveix directament `../web/`. Executa les ordres des de `server/`; no es genera ni es manté cap còpia del frontend dins del JAR.

Per aturar PostgreSQL conservant les dades:

```powershell
docker compose down
```

## Configuració

| Variable d'entorn | Valor local per defecte | Ús |
|---|---|---|
| `CDV_SERVER_PORT` | `8081` | Port HTTP de Spring Boot |
| `CDV_DATABASE_PORT` | `55432` | Port que publica Compose |
| `CDV_DATABASE_URL` | `jdbc:postgresql://localhost:55432/campus_vida` | Connexió JDBC del backend |
| `CDV_DATABASE_USER` | `campus_vida` | Usuari JDBC |
| `CDV_DATABASE_PASSWORD` | `campus_vida_local` | Contrasenya JDBC i del servei Compose local |
| `CDV_WEB_LOCATION` | `file:../web/` | URL de directori estàtic, acabada en `/` |
| `CDV_SESSION_SECURE` | `false` | Cookie limitada a HTTPS quan s'estableix a `true` |
| `CDV_MAIL_HOST` / `CDV_MAIL_PORT` | `localhost` / `1025` | SMTP. Per defecte, el Mailpit de Compose (correus visibles a http://localhost:8025) |
| `CDV_MAIL_USER` / `CDV_MAIL_PASSWORD` | buits | Credencials SMTP de producció |
| `CDV_MAIL_FROM` | `no-reply@campusvida.local` | Remitent dels correus |
| `CDV_PUBLIC_URL` | `http://localhost:8081` | Adreça pública de la web, per als enllaços dels correus |

Si canvies el port de Compose, actualitza també l'URL JDBC. Les variables per a Spring s'han de definir a l'entorn del procés; Spring no carrega automàticament els fitxers `.env` de Compose. Les credencials per defecte són només per al desenvolupament local. Canviar-les després d'inicialitzar un volum no canvia la contrasenya del PostgreSQL ja creat.

Per executar el JAR, conserva `web/` al costat de `server/` i executa des de `server/`, o defineix una ubicació absoluta com `CDV_WEB_LOCATION=file:D:/github/campus-que-donen-vida/web/`.

## Proves i construcció

Des de `server/`:

```powershell
.\mvnw.cmd -B verify
```

Les proves HTTP de la frontera pública i les proves de domini no necessiten base de dades.

Les proves d'integració utilitzen PostgreSQL efímer amb Testcontainers i peticions HTTP reals. Comproven migracions, registre, hash, restriccions, duplicats simultanis, rollback, CSRF, rotació i invalidació de sessió, login, administrador inicial i persistència entre instàncies. Si Docker no està disponible es marquen com a **omeses**, no com a superades. No utilitzen la base de desenvolupament.

El JAR executable es genera a `server/target/campus-vida-0.0.1-SNAPSHOT.jar`.

## Provar els comptes i crear l'administrador

Consulta [la guia API](API.md) per obtenir el token CSRF i executar un registre, consultar la sessió i tancar-la des de PowerShell.

Per crear el **primer administrador**, amb PostgreSQL en marxa, construeix el JAR i executa des de `server/` en un terminal interactiu:

```powershell
.\mvnw.cmd -B package
java "-Dloader.main=cat.campusvida.bootstrap.ProvisionAdmin" -cp target/campus-vida-0.0.1-SNAPSHOT.jar org.springframework.boot.loader.launch.PropertiesLauncher
```

La comanda demana correu i contrasenya amb confirmació. La contrasenya no es mostra ni es passa com a argument. Si ja hi ha un administrador, no en crea un altre. No hi ha contrasenyes administratives predeterminades ni un endpoint públic per donar d'alta personal.

Els comptes i perfils són persistents a PostgreSQL. Les sessions es desen **en memòria del servidor**, caduquen després de 30 minuts d'inactivitat i es perden en reiniciar-lo; es pot tornar a entrar amb les mateixes credencials.

## Notes

Les regles de negoci existents són la referència funcional: primera donació validada per curs, punts segons campanya i classificació proporcional al nombre d'estudiants. El backend les aplica independentment del navegador.

Les funcions `compteDonant`, `gestioPersones` i `gestioUniversitats` estan activades a `config.js`. El QR personal continua pendent de definició.

En mode demostració (sense servidor) l'opció «He oblidat la contrasenya» s'amaga, perquè no hi ha correu.

Abans d'utilitzar comptes i historials reals, també queden pendents els textos de privacitat i la revisió del tractament de dades personals.

Consulta [l'arquitectura](ARCHITECTURE.md) i [el contracte API](API.md) per al detall de cada part.
