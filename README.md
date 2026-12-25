# Campus que donen vida

Prototip web d'una competició solidària de donació de sang entre universitats catalanes. Cada estudiant representa la seva universitat, i la seva primera donació validada del curs suma punts a una classificació col·lectiva.

**[Veure la demo](https://campus-que-donen-vida.netlify.app)**

![Pàgina d'inici amb la classificació en directe](docs/captures/inici.png)

## El repte

El Banc de Sang i Teixits va proposar un repte real a l'assignatura Comunicació Corporativa i Màrqueting en Internet de TecnoCampus: ajudar al relleu generacional dels donants de sang. La nostra resposta converteix una acció individual en un objectiu compartit, sense premis materials:

- **Atraure donants nous.** Només puntua la primera donació de cada curs.
- **Competir en igualtat.** La puntuació és proporcional al nombre d'estudiants, perquè un campus petit també pugui guanyar.
- **Validar de manera fiable.** Cada donació es confirma amb un codi de 6 xifres que es mostra al punt de donació i canvia cada 5 minuts.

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
