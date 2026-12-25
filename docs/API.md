# API de comptes

Base: /api. Entrada i sortida JSON amb camps en català compatibles amb el formulari actual. Les identitats del servidor són UUID; els identificadors d'universitat són enters.

La web (`web/js/config.js`, `adapter: "auto"`) fa servir aquesta API quan la serveix el backend, i passa sola al mode demostració (dades al navegador) quan no troba `GET /api/health`, per exemple amb un servidor estàtic.

## Endpoints implementats

| Mètode i ruta | Accés | Resultat |
|---|---|---|
| GET /api/health | Públic | 200, estat del procés HTTP |
| GET /api/universitats | Públic | 200, catàleg d'universitats |
| GET /api/auth/csrf | Públic | 200, token CSRF i nom de capçalera |
| POST /api/auth/registre | Públic, amb CSRF | 201, compte d'estudiant i sessió iniciada |
| POST /api/auth/login | Públic, amb CSRF | 200, compte i sessió iniciada |
| GET /api/auth/me | Sessió autenticada | 200, compte de la sessió |
| POST /api/auth/logout | Amb CSRF | 204, invalida la sessió i esborra la cookie |
| POST /api/auth/recuperar | Públic, amb CSRF | 202 sempre; si el compte existeix, envia un enllaç per correu |
| POST /api/auth/restablir | Públic, amb CSRF | 204, contrasenya nova amb un enllaç vàlid |
| GET /api/guanyadores | Públic | 200, guanyadora de cada curs tancat |
| GET /api/punts | Públic | 200, punts de donació |
| GET /api/campanyes | Públic | 200, totes les campanyes per data d'inici |
| GET /api/classificacio?curs= | Públic | 200, classificació del curs |
| GET /api/estadistiques/generals | Públic | 200, totals de la plataforma |
| GET /api/me | Estudiant | 200, perfil, historial i posició |
| GET /api/me/previsio?data= | Estudiant | 200, què faria una donació en aquesta data |
| PATCH /api/me | Estudiant, amb CSRF | 200, nom, cognoms i universitat |
| POST /api/me/contrasenya | Estudiant, amb CSRF | 204, canvia la contrasenya |
| GET /api/me/exportacio | Estudiant | 200, còpia de totes les seves dades |
| DELETE /api/me | Estudiant, amb CSRF | 204, elimina el compte i tanca la sessió |
| GET /api/estadistiques | Administrador | 200, estadístiques de gestió |
| POST /api/campanyes | Administrador, amb CSRF | 201, campanya creada |
| PATCH /api/campanyes/{id} | Administrador, amb CSRF | 200, activa o desactiva la campanya |
| GET /api/estudiants | Administrador | 200, persones registrades (cerca, filtre, ordre, pàgines) |
| GET /api/estudiants/{id} | Administrador | 200, fitxa i donacions d'una persona |
| GET /api/estudiants/exportacio.csv | Administrador | 200, CSV per a Excel |
| POST /api/universitats | Administrador, amb CSRF | 201, universitat nova |
| PUT /api/universitats/{id} | Administrador, amb CSRF | 200, universitat actualitzada |
| POST /api/donacions | Estudiant, amb CSRF | 201, donació ja validada |
| DELETE /api/donacions/{id} | Administrador, amb CSRF | 204, retira la donació; 404 si no existeix |

El logout el processa el filtre de Spring Security; no redirigeix a cap pàgina. És idempotent amb un token vàlid. Qualsevol altra ruta torna 403 (`denyAll`).

## Registre

POST /api/auth/registre rep:

~~~json
{
  "nom": "Anna",
  "cognom": "Garcia",
  "email": "anna@example.cat",
  "contrasenya": "<contrasenya escollida>",
  "universitatId": 4
}
~~~

El correu es normalitza eliminant espais als extrems i passant a minúscules. Nom i cognoms es retallen i admeten entre 1 i 100 caràcters; el correu admet com a màxim 254 caràcters. La contrasenya no es retalla: ha de tenir almenys 8 caràcters Unicode, no ser només espais i ocupar com a màxim 72 bytes UTF-8, perquè s'utilitza BCrypt. El compte i el perfil es desen dins d'una única transacció.

Només s'accepten aquests cinc camps. No es poden enviar rol, estat, ID, data de creació ni altres propietats. El rol es fixa al servidor com a STUDENT. La universitat ha d'existir al catàleg. La base de dades també imposa la unicitat del correu.

Retorna 201 amb Location: /api/auth/me i aquesta forma de resposta:

~~~json
{
  "id": "<UUID del compte>",
  "nom": "Anna",
  "cognom": "Garcia",
  "email": "anna@example.cat",
  "tipus": "estudiant",
  "universitatId": 4,
  "dataRegistre": "<instant UTC ISO-8601>"
}
~~~

No retorna contrasenya, hash, entitat JPA ni token d'autenticació. L'autenticació queda vinculada a una cookie de sessió HttpOnly. La data té precisió de microsegons, igual que PostgreSQL.

## Login i consulta de sessió

POST /api/auth/login rep únicament email i contrasenya. Una entrada correcta retorna la mateixa forma de compte que el registre. Un administrador té tipus "admin", universitatId i cognom nuls, i el seu correu com a nom visible fins que existeixi una gestió de perfils del personal.

GET /api/auth/me identifica el compte a partir de la sessió. No accepta cap ID de client per escollir una altra persona. Les capçaleres X-User-Id i X-User-Roles no autentiquen ningú. La consulta torna a comprovar que el compte està habilitat i continua existint.

Les credencials incorrectes, els correus inexistents i els comptes desactivats comparteixen el mateix error públic. Un login fallit no crea una identitat autenticada. Els camps de login no poden ser buits; la contrasenya d'entrada admet com a màxim 72 caràcters i no s'accepten més de 72 bytes UTF-8.

## CSRF i cookie

1. Fes GET /api/auth/csrf conservant les cookies. Respon amb token, headerName i parameterName.
2. Envia token a la capçalera indicada per headerName en cada POST.
3. Després de registrar-te, entrar o sortir, torna a obtenir el token abans de la següent escriptura.

La resposta CSRF manté la protecció BREACH de Spring Security; envia el valor retornat sense transformar-lo. El token es guarda a la sessió, no en una cookie accessible a JavaScript.

La cookie és CDV_SESSION, HttpOnly i SameSite=Lax; en HTTPS cal configurar CDV_SESSION_SECURE=true. La sessió es desa en memòria i caduca després de 30 minuts d'inactivitat. En registrar-se o entrar es canvia el seu identificador. En sortir, la sessió queda invalidada i una cookie antiga ja no permet accedir.

Un reinici elimina les sessions en memòria, però els comptes es conserven a PostgreSQL.

## Universitats

GET /api/universitats retorna una llista ordenada per ID. Cada element conté id, nom, sigla, ciutat, numEstudiants i estudiantsOrientatius.

Els 12 identificadors coincideixen amb el catàleg existent de la web. Els noms són els del projecte; les xifres d'estudiants són de demostració i s'identifiquen amb estudiantsOrientatius=true. No són xifres oficials.

## Donacions

POST /api/donacions registra i valida una donació en un sol pas. Cos:

~~~json
{"puntId": 5, "codi": "123456"}
~~~

El codi és el TOTP que es veu al punt de donació (6 xifres, finestres de 5 minuts; s'accepta la finestra actual i l'anterior). El servidor el recalcula amb el secret del punt, que no surt mai del servidor. Resposta 201:

~~~json
{"id": 1, "data": "2027-01-20", "litres": 0.45, "puntsGenerats": 10.00, "validada": true,
 "punt": {"id": 5, "nom": "Autobús mòbil al campus"}, "campanya": null}
~~~

Regles: la data és sempre la d'avui (zona Europe/Madrid), els litres són 0,45, entre dues donacions han de passar almenys 2 mesos naturals, i només la primera donació del curs (1 de setembre - 31 d'agost) suma punts: 10 x el multiplicador de la campanya activa més alta que cobreixi la data. Després de 5 codis erronis en 10 minuts, l'usuari rep 429 fins que passi la finestra, fins i tot amb el codi correcte (límit en memòria; es reinicia amb el servidor).

## Errors

Format:

~~~json
{"error":"Missatge per mostrar","codi":"validacio","camp":"universitat"}
~~~

| HTTP | Codi | Cas |
|---|---|---|
| 400 | peticio | JSON incorrecte, tipus no vàlid o propietats desconegudes |
| 401 | no-autenticat | Falta sessió en una ruta protegida |
| 401 | credencials | Credencials incorrectes o compte no disponible |
| 403 | prohibit | CSRF absent o invàlid, o operació no autoritzada |
| 409 | correu-duplicat | Correu ja registrat, inclosos registres simultanis |
| 409 | conflicte | Una restricció impedeix desar el compte |
| 409 | interval | Menys de 2 mesos des de l'última donació |
| 422 | validacio | Camps invàlids, universitat inexistent o camp `punt` (punt inexistent) |
| 422 | codi-incorrecte | Codi erroni, caducat o d'un altre punt (camp `codi`) |
| 429 | massa-intents | 5 codis erronis en 10 minuts (camp `codi`) |

El camp d'error d'universitat és "universitat", com espera el formulari actual. No es retornen valors rebutjats, SQL ni dades internes de les excepcions.

## Prova manual amb PowerShell

Amb PostgreSQL i el backend en marxa, executa aquest exemple en un terminal. Get-Credential demana un correu nou i la contrasenya; no incloguis la contrasenya en ordres ni fitxers.

~~~powershell
$base = 'http://localhost:8081'
$credentials = Get-Credential -Message 'Correu nou i contrasenya per al registre'
$browser = New-Object Microsoft.PowerShell.Commands.WebRequestSession

Invoke-RestMethod "$base/api/universitats"

$csrf = Invoke-RestMethod "$base/api/auth/csrf" -WebSession $browser
$headers = @{}
$headers[$csrf.headerName] = $csrf.token
$body = @{
    nom = 'Anna'
    cognom = 'Garcia'
    email = $credentials.UserName
    contrasenya = $credentials.GetNetworkCredential().Password
    universitatId = 4
} | ConvertTo-Json

$request = @{
    Uri = "$base/api/auth/registre"
    Method = 'Post'
    WebSession = $browser
    Headers = $headers
    ContentType = 'application/json; charset=utf-8'
    Body = [System.Text.Encoding]::UTF8.GetBytes($body)
}
Invoke-RestMethod @request
$request = $null
$body = $null
$credentials = $null

Invoke-RestMethod "$base/api/auth/me" -WebSession $browser

$csrf = Invoke-RestMethod "$base/api/auth/csrf" -WebSession $browser
$headers = @{}
$headers[$csrf.headerName] = $csrf.token
Invoke-RestMethod "$base/api/auth/logout" -Method Post -WebSession $browser -Headers $headers

# Ara retorna 401:
Invoke-RestMethod "$base/api/auth/me" -WebSession $browser
~~~

Per provar el login, obtén un nou token i envia a /api/auth/login un JSON amb email i contrasenya, conservant la mateixa WebRequestSession.

## Lectures públiques i de l'estudiant

Tot es calcula a partir de la taula `donations` a cada petició, així que la classificació mai pot discrepar de les dades. Només la primera donació validada d'un estudiant en un curs porta punts (10 per cada multiplicador de la campanya activa més alta de la data); aquesta regla s'aplica quan es desa la donació.

### GET /api/punts

Ordenat per id: `[{ id, nom, tipus, adreca, horari }]`. Mai inclou el secret TOTP.

### GET /api/campanyes

`[{ id, nom, dataInici, dataFi, multiplicador, activa, descripcio }]`, per `dataInici`. Les campanyes desactivades també hi surten, marcades amb `activa: false`.

### GET /api/classificacio?curs=2026-2027

`{ curs, files, actualitzat }`. Cada fila: `id, nom, sigla, ciutat, numEstudiants, registrats, donants, donacions, puntsTotals, litresTotals, puntuacio, posicio`. `puntuacio` és `puntsTotals` per cada 1.000 estudiants de la universitat, arrodonida a 2 decimals. Ordre: puntuació, litres i nom (ordre català).

Sense `curs`, es fa servir el curs actual si ja té donacions (o si no n'hi ha cap); si no, el darrer curs amb dades. Un `curs` mal format o amb anys no consecutius torna 422 (`camp: "curs"`). El curs va de l'1 de setembre al 31 d'agost.

### GET /api/estadistiques/generals

`{ estudiants, universitats, donacions, validades, litres }`, acumulat de tots els cursos.

### GET /api/me

`{ usuari, universitat, donacions, classificacio, curs }`. `donacions` va de la més recent a la més antiga, cadascuna amb `punt` i `campanya` (o `null`); `classificacio` és la fila de la universitat de l'estudiant. Només conté dades del mateix estudiant.

### GET /api/me/previsio?data=2026-11-10

`{ primera, campanya }`: si la donació sumaria punts (és la primera del curs de la data) i quina campanya s'hi aplicaria (`{ id, nom, multiplicador }` o `null`). Sense `data`, la d'avui del servidor. Una data mal formada torna 422 (`camp: "data"`). Només informa: en registrar una donació, el servidor fa servir sempre la seva data.

## Administració

Requereixen un compte `ADMIN`, creat amb `cat.campusvida.bootstrap.ProvisionAdmin`; un estudiant rep 403 i una petició sense sessió 401.

### GET /api/estadistiques

`{ curs, generals, perUniversitat, perCampanya, perMes }`. `perUniversitat` té les mateixes files que la classificació; `perCampanya` és `[{ nom, n }]` amb «Sense campanya» al davant; `perMes` és `[{ mes: "2026-11", n }]`.

### POST /api/campanyes

Cos: `{ nom, dataInici, dataFi, multiplicador, descripcio }`. El multiplicador ha d'estar entre 1 i 5. Els errors 422 porten el nom de camp del formulari: `nom`, `inici`, `fi` (també quan la fi és anterior a l'inici) i `mult`.

### DELETE /api/donacions/{id}

Retira una donació. Desapareix del perfil del donant, de la classificació i de les estadístiques, perquè totes es calculen a partir de la taula de donacions. L'interval de 2 mesos es torna a calcular amb les donacions que queden. Si era la donació que puntuava aquell curs, la següent del mateix curs passa a puntuar amb el multiplicador de la seva campanya. També s'esborren els intents fallits de codi del donant. 404 si no existeix.

### PATCH /api/campanyes/{id}

Cos: `{ activa }`. 404 si no existeix. Només afecta les donacions que es registrin a partir d'aquell moment: els punts ja concedits mantenen el multiplicador amb què es van concedir.

## Compte del donant

- `PATCH /api/me` amb `{ nom, cognom, universitatId }`. La universitat només es pot canviar mentre no hi hagi cap donació validada (422, `camp: "universitat"`); el nom sempre.
- `POST /api/me/contrasenya` amb `{ actual, nova }`. Si l'actual no és correcta: 422 amb `codi: "credencials"` i `camp: "actual"`. Les altres sessions obertes del mateix compte no es tanquen.
- `GET /api/me/exportacio`: `{ exportatEl, persona, universitat, donacions: [{ data, validada, litres, punts, punt, campanya }] }`.
- `DELETE /api/me`: esborra el compte; la base de dades esborra en cascada el perfil, les donacions i els enllaços de recuperació. Les donacions deixen de comptar a la classificació.

## Gestió de persones i universitats

- `GET /api/estudiants?q=&universitatId=&pagina=1&mida=15&ordre=cognom&direccio=asc` torna `{ total, pagina, mida, items }`. La cerca ignora accents i majúscules. `ordre` només admet `cognom`, `email`, `universitatSigla`, `donacions`, `ultimaDonacio` i `dataRegistre`; `mida` entre 1 i 100.
- `GET /api/estudiants/{id}` (UUID): `{ estudiant, universitat, donacions }`; 404 si no existeix.
- `GET /api/estudiants/exportacio.csv`: UTF-8 amb BOM, separador `;`, CRLF. Les cel·les que començarien una fórmula (`= + - @`) es prefixen amb `'`.
- `POST /api/universitats` i `PUT /api/universitats/{id}` amb `{ nom, sigla, ciutat, numEstudiants }` (s'accepta i s'ignora `id` al cos). La sigla no es pot repetir (422, `camp: "sigla"`). Un nombre d'estudiants introduït pel personal deixa de ser orientatiu.

`compte.html` i `usuaris.html` estan activades; `universitats.html` funciona però està amagada (`funcions.gestioUniversitats` a `config.js`).

## Recuperació de contrasenya

1. `POST /api/auth/recuperar` amb `{ email }` respon sempre 202, existeixi o no el compte. Si existeix, envia un correu amb `CDV_PUBLIC_URL/restablir.html#token=…`.
2. `POST /api/auth/restablir` amb `{ token, contrasenya }` → 204. Un enllaç caducat, ja usat o substituït torna 422 amb `camp: "token"`; una contrasenya feble torna 422 amb `camp: "contrasenya"` sense gastar l'enllaç.

L'enllaç caduca als 30 minuts, només serveix una vegada, i demanar-ne un de nou invalida l'anterior. Com a màxim s'envia un correu per minut i compte. Només se'n desa el hash SHA-256. El token va al fragment de l'URL (`#`), que el navegador no envia a cap servidor, i la pàgina l'esborra de la barra d'adreces. Si l'SMTP falla, la resposta continua sent 202 i només queda un error al log, sense l'adreça.

En desenvolupament, el correu va a Mailpit (servei de `compose.yaml`) i es llegeix a http://localhost:8025. En producció cal configurar `CDV_MAIL_HOST`, `CDV_MAIL_PORT`, `CDV_MAIL_USER`, `CDV_MAIL_PASSWORD`, `CDV_MAIL_FROM` i `CDV_PUBLIC_URL`.

## Perfil `demo`

`GET /api/demo` només existeix amb el perfil `demo` (`server/demo.ps1`) i respon `{ "demo": true }`, perquè la web mostri els botons d'accés ràpid; mai envia contrasenyes. Aquest perfil omple una base de dades buida amb dades fictícies i els dos comptes compartits de `CREDENCIALS.md`, de contrasenya pública: no s'ha de fer servir mai en producció. Les persones fictícies tenen una contrasenya aleatòria que no es desa enlloc i no poden iniciar sessió. `GET /api/demo/codi/{id}` (també només amb el perfil `demo`) respon `{ codi, segonsRestants }` amb el codi actual del punt, el que mostraria la seva pantalla. Així `codi-exemple.html` funciona des de qualsevol dispositiu: el navegador només calcula el codi en `localhost` o HTTPS. Mai envia el secret, però sí codis vàlids: per això és només de demostració. 404 si el punt no existeix.

Sense el perfil, les dues rutes tornen 404.
