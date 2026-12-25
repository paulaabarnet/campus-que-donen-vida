# Credencials de la demo

Comptes compartits per a tot l'equip i per al dia de la presentació. **Són de demostració i les contrasenyes són públiques** (és un projecte de classe). No les facis servir enlloc més.

| Rol | Correu | Contrasenya | Qui és |
|---|---|---|---|
| Personal (administrador) | `admin@campusvida.cat` | `admin2026` | Personal del Banc de Sang |
| Donant (estudiant) | `estudiant@campusvida.cat` | `estudiant2026` | Nil Exemple, Universitat TecnoCampus |

També hi ha botons d'accés ràpid: «Entra com a donant de prova» a la pàgina d'entrada i «Entra com a personal de prova» a «Accés del personal».

## On funcionen

- **Sense servidor** (obrint `web/index.html` o amb un servidor estàtic): la web crea aquests comptes al navegador.
- **Amb el servidor** (doble clic a `demo.cmd`, que executa `server\demo.ps1` amb el perfil `demo`): es creen en una base de dades buida.

Totes dues versions tenen també 168 persones fictícies (`estudiantN@demo.cat`) per omplir la classificació i les estadístiques. **No poden iniciar sessió**: només serveixen com a dades.

Si veniu d'una versió anterior (comptes `anna@demo.cat` i `admin@bst.cat`):

- **Servidor:** executa `powershell -ExecutionPolicy Bypass -File server\demo.ps1 -Reinicia` una vegada. Esborra la base de dades i la torna a omplir amb aquests comptes.
- **Sense servidor:** les dades del navegador es regeneren soles en obrir la web. Si cal, fes servir l'enllaç «Reinicia les dades de demostració» del peu de pàgina.

## Provar donacions tantes vegades com calgui

En Nil comença sense donacions, així que la primera suma punts per a TecnoCampus. Per tornar-ho a provar sense esperar els 2 mesos entre donacions:

1. Entra com a **donant** → «Donar sang». L'enllaç «Demostració: obre el codi del punt» mostra el codi; copia'l i registra la donació.
2. Entra com a **personal** → «Persones» → cerca «Exemple» → obre la fitxa → **Retira** la donació.
3. La donació desapareix del perfil, de la classificació i de les estadístiques, i l'interval de 2 mesos es torna a calcular sense ella. Ja pots tornar a donar, i tornarà a ser la primera del curs.

## Altres adreces (amb el servidor)

Des d'altres dispositius de la mateixa xarxa, canvia `localhost` per l'adreça que mostra `demo.cmd` en arrencar (vegeu la guia tècnica, «Connectar-se des d'altres dispositius»).


- Web: http://localhost:8081
- Codi del punt de donació: http://localhost:8081/codi-exemple.html
- Correus enviats (recuperació de contrasenya): http://localhost:8025
