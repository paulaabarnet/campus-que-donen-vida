# Arquitectura de comptes i autenticació

> Document de la primera fase del projecte, centrada en els comptes. L'estat final és a la [guia tècnica](GUIA_TECNICA.md).

## Tecnologia i capes

Backend Java 25 amb Spring Boot 4.1.1, Maven Wrapper, Spring Data JPA/Hibernate, Spring Security i PostgreSQL.

| Capa | Responsabilitat |
|---|---|
| api | Endpoints, DTO d'entrada, errors i respostes HTTP |
| application | Casos d'ús, transaccions, DTO i mapejadors |
| domain | Entitats JPA i invariants |
| persistence | Repositoris Spring Data JPA |
| configuration | PasswordEncoder, autenticació i sessió |
| bootstrap | Procés interactiu d'alta del primer administrador |

Els DTO d'entrada utilitzen Command i els de sortida Information. Els controladors no exposen entitats JPA. Les consultes i el mapeig es fan dins de les transaccions dels serveis, amb open-in-view=false.

## Requisits i model

La fitxa de concepte P102 demana perfils d'estudiant vinculats a una universitat, historial, QR i validació per personal autoritzat. P103 afegeix la identificació única de donacions i separa les bonificacions de punts dels litres i donants reals. P101 aporta context d'exploració.

En aquest bloc només s'implementen comptes i universitats. Les dades mèdiques, el QR i les donacions queden fora de l'abast. Correu i contrasenya provenen del formulari actual i del disseny d'autenticació; no són camps detallats en aquells documents de concepte.

- User: UUID, correu normalitzat únic, hash, rol STUDENT/ADMIN, estat i data UTC de creació.
- StudentProfile: nom i cognoms, compte i universitat. Comparteix la clau primària UUID amb User mitjançant MapsId; això impedeix dos perfils per compte.
- University: identificadors numèrics estables, nom, sigla, ciutat i nombre orientatiu d'estudiants.

Una universitat té molts estudiants; un estudiant té una universitat. Les relacions estan protegides amb claus foranes. El personal administrador no necessita perfil d'estudiant. En les respostes actuals utilitza el seu correu com a nom visible.

## Esquema i transaccions

Flyway aplica:
- V1: taules, índexs, correu únic, valors de rol i relacions.
- V2: les 12 universitats, amb els mateixos identificadors que la web i xifres de demostració marcades explícitament.

Hibernate només valida l'esquema amb ddl-auto=validate. No hi ha actualitzacions automàtiques, taules alternatives H2 ni dades personals de demostració al servidor.

RegistrationService valida l'entrada, comprova la universitat i crea compte i perfil dins d'una transacció. El compte es força a STUDENT. La cerca prèvia de correu millora l'error habitual; la restricció UNIQUE és l'autoritat final davant peticions concurrents. Una fallada d'inserció del perfil reverteix també el compte. La sessió només s'inicia després de tornar del servei i haver confirmat la transacció.

## Autenticació

DatabaseUserDetailsService carrega l'usuari per correu normalitzat. DaoAuthenticationProvider comprova el hash amb un PasswordEncoder delegat que crea BCrypt amb cost 12 i prefix de format {bcrypt}. El camp de hash té 255 caràcters per permetre evolució del format; no es guarda la contrasenya.

La política exigeix almenys 8 caràcters Unicode i un màxim de 72 bytes UTF-8. No es retallen ni es trunquen contrasenyes. Els DTO redacten les credencials en toString i les respostes mai les inclouen.

Després de validar credencials, AuthenticationSessionService:
1. Crea una identitat de sessió amb UUID i autoritats, sense hash ni entitat JPA.
2. Canvia l'identificador de sessió.
3. Esborra el token CSRF anterior.
4. Desa explícitament el SecurityContext al repositori de sessió.

El registre segueix la mateixa estratègia de sessió amb autoritat STUDENT. El login obté les autoritats del compte al servidor. Les capçaleres del client no acrediten identitat. /auth/me utilitza l'UUID de la sessió i comprova que el compte encara està habilitat.

Les sessions són en memòria, caduquen després de 30 minuts d'inactivitat i es perden en reiniciar el servidor. El compte persistent permet tornar a entrar. Spring Session JDBC, revocació administrativa de totes les sessions i desplegament amb múltiples instàncies queden per a una fase posterior.

El filtre de logout de Spring Security invalida la sessió, neteja el context i CSRF, elimina CDV_SESSION i retorna 204.

## CSRF i superfície pública

CSRF continua actiu, inclosos registre, login i logout. Un endpoint públic proporciona el token que s'ha d'enviar a la capçalera retornada. Cal renovar-lo després de registrar-se, entrar i sortir. Es manté la protecció BREACH de Spring Security.

Són públics el frontend de lectura, health, universitats, CSRF i els POST de registre i login. /auth/me exigeix sessió. La resta de rutes de negoci es deneguen fins que s'implementin. No hi ha HTTP Basic, JWT, formulari de login autogenerat ni compte predeterminat.

## Primer administrador

ProvisionAdmin arrenca un context no web amb JPA, Flyway i AdminProvisioningService. No exposa cap endpoint i no carrega els controladors HTTP. Demana credencials a la consola, amb la contrasenya oculta i confirmació. Rebutja arguments i execució sense terminal interactiu; esborra els arrays de contrasenya en acabar.

AdminProvisioningService utilitza una transacció i un bloqueig assessor PostgreSQL per serialitzar el provisionament. Rebutja l'operació si ja hi ha un administrador o si el correu està ocupat. No transforma un estudiant en administrador i no existeixen credencials públiques predeterminades.

## Dependències afegides

- spring-boot-starter-flyway: executa i valida migracions abans de JPA.
- flyway-database-postgresql: suport específic de PostgreSQL per Flyway.

Es mantenen els starters Web MVC, JPA, Security i Validation, el controlador PostgreSQL i les dependències de prova de Spring, Security i Testcontainers. Surefire carrega Mockito com a agent d'inici per evitar l'adjunció dinàmica a Java 25.

## Aïllament i frontend

Compose utilitza nom campus-vida, PostgreSQL a localhost:55432, base campus_vida i volum propi. Spring escolta al port 8081 per defecte. Les proves utilitzen un contenidor efímer amb ports aleatoris i mai la base de desenvolupament.

Spring serveix directament el directori extern web/, sense copiar-lo al JAR. La web continua en mode local per defecte. Aquesta implementació no connecta el formulari del navegador a PostgreSQL. La integració del client requereix autorització per editar web/ i endpoints addicionals per a les altres pantalles.

## Validació amb codi TOTP

La donació es valida en el moment de registrar-la: l'estudiant escriu el codi que veu al punt de donació. S'ha triat un codi compartit per punt i la bona fe perquè no hi ha recompensa material i no s'ha d'afegir feina al personal (només cal tenir el codi visible). No pretén evitar tot frau.

El codi és un TOTP (RFC 6238): HMAC-SHA1, 6 dígits, finestres de 300 s; la clau són els bytes UTF-8 del text del secret de `donation_points.secret`. El servidor recalcula el codi a cada petició i accepta la finestra actual i l'anterior; no desa codis ni executa jobs. El secret no apareix en cap DTO, resposta ni log. El generador real és un dispositiu extern al punt; a la web només hi ha `codi-exemple.html`, que usa secrets de demostració (`web/js/totp.js`).

**Els secrets de la migració `V4` són de demostració (`demo-secret-punt-<id>-not-for-production`) i s'han de substituir abans de publicar.**

`DonationService.register` aplica: límit d'intents (en memòria, 5 en 10 min per usuari) -> punt -> codi -> bloqueig de la fila de l'estudiant (serialitza enviaments simultanis) -> interval de 2 mesos -> punts i campanya -> alta. Divergència coneguda: la web local usa 60 dies (`DIES_ENTRE_DONACIONS` a `config.js`) i el servidor 2 mesos naturals.

## Verificació i límits

La suite combina proves de domini, frontera HTTP i integració amb PostgreSQL real mitjançant Testcontainers. Comprova migracions, restriccions, normalització, contrasenyes, duplicats concurrents, rollback, permisos, CSRF, cookie, sessió, logout, administrador i persistència entre instàncies. Amb Docker absent, les proves d'integració s'ometen explícitament.

No s'implementen en aquest bloc recuperació per correu, verificació de correu, límit d'intents de login, administració de comptes ni QR. Es documenta el flux de desenvolupament local; no s'ha publicat cap servei.
