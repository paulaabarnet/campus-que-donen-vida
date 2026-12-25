# Campus que donen vida

Prototip web d'una competició solidària de donació de sang entre universitats catalanes. Cada estudiant representa la seva universitat, i la seva primera donació validada del curs suma punts a una classificació col·lectiva.

És el projecte de l'assignatura **Comunicació Corporativa i Màrqueting en Internet**, de quart curs, a TecnoCampus (2026-2027), fet a partir d'un repte real del Banc de Sang i Teixits.

**[Veure la demo](https://paulaabarnet.github.io/campus-que-donen-vida/)**

![Pàgina d'inici amb la classificació en directe](docs/captures/inici.png)

## El repte

El Banc de Sang i Teixits ens va plantejar un repte real: **com aconseguir que més joves donin sang**.

Els donants envelleixen i el relleu no arriba. L'edat mitjana és de 55 anys, i d'aquí a una dècada el 40 % dels donants actuals s'hauran jubilat (La Vanguardia, 21/06/2025). Calia trobar una manera de connectar amb els menors de 30 anys i animar-los a fer la primera donació.

## La nostra solució

Convertir la donació en un objectiu compartit: **una competició solidària entre universitats** que dura tot el curs. Ens vam inspirar en la UNIRUN, la cursa universitària per equips, on l'esforç de cadascú suma per al resultat de tots.

1. L'estudiant crea el seu perfil i tria la universitat que representa.
2. Dona sang en un dels punts de donació.
3. Valida la donació amb el codi de 6 xifres que es mostra al punt i que canvia cada 5 minuts.
4. La seva universitat puja a la classificació.

La idea se sosté en tres decisions:

- **Atraure donants nous.** Només puntua la primera donació de cada curs, i així tampoc s'anima ningú a donar més sovint del compte.
- **Competir en igualtat.** La puntuació és proporcional al nombre d'estudiants, perquè un campus petit també pugui guanyar.
- **Motivar sense premis materials.** El que mou a participar és l'orgull de campus i el reconeixement col·lectiu.

## Què s'hi pot fer

- **Donants:** crear un perfil, registrar una donació, seguir la classificació per punts o per litres, consultar les campanyes i trobar on donar.
- **Personal:** crear campanyes, veure estadístiques de participació i gestionar persones i universitats.

![Classificació de les universitats](docs/captures/classificacio.png)

![Estadístiques per al personal](docs/captures/estadistiques.png)

## Equip

Projecte universitari en equip de quatre persones, curs 2026-2027, en què Paula Barnet va treballar sobretot la idea, el concepte i la validació del prototip.

## Tecnologia

- **Frontend:** HTML, CSS i JavaScript, sense frameworks
- **Backend:** Java 25, Spring Boot, Spring Security i JPA
- **Base de dades:** PostgreSQL, amb migracions Flyway

## Provar-ho

Descarrega el repositori i obre `web/index.html` amb el navegador. Funciona sense servidor, amb dades fictícies desades al mateix navegador. Els comptes de prova són a [CREDENCIALS.md](CREDENCIALS.md).

Per executar-lo amb el servidor i la base de dades, consulta la [guia tècnica](docs/GUIA_TECNICA.md). També hi ha la documentació de l'[API](docs/API.md) i de l'[arquitectura](docs/ARCHITECTURE.md).

## Avís

És un prototip acadèmic, no un servei oficial del Banc de Sang i Teixits. Les persones, les donacions i els resultats són ficticis. Els noms i logotips de les universitats i del Banc de Sang i Teixits pertanyen als seus titulars.
