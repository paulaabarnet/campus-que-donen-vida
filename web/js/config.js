// ===================================================
// CAMPUS QUE DONEN VIDA — js/config.js
// Configuració de la instal·lació. És l'ÚNIC fitxer que cal editar
// per adaptar la plataforma a una altra organització o territori.
// ===================================================
//
// Es carrega abans que la resta de scripts. Els textos legals, el peu de
// pàgina, els colors i les regles de la competició surten d'aquí.
// (Els <title> i <meta> dels HTML són estàtics: cal revisar-los en clonar.)
// ===================================================

window.CDV_CONFIG = {

  // --- Organització titular --------------------------------------------------
  organitzacio: {
    nom: "Banc de Sang i Teixits",
    sigla: "BST",
    web: "https://www.bancsang.net",
  },

  // --- Aplicació ---------------------------------------------------------------
  app: {
    nom: "Campus que donen vida",
    llengua: "ca-ES",
  },

  // --- Origen de les dades ---------------------------------------------------
  // "auto"   → si la web la serveix el backend (server/), parla amb la seva API; si no hi ha API (per
  //            exemple, servint web/ amb un servidor estàtic), funciona en mode demostració amb dades locals.
  // "remote" → sempre l'API REST del servidor.
  // "local"  → sempre dades al navegador (demostració, sense servidor).
  adapter: "auto",
  apiBase: "/api",             // només per a adapter "remote"
  pollingSegons: 10,           // freqüència d'actualització de la classificació en directe (remote)

  // --- Funcions actives -----------------------------------------------------------
  // Funcions opcionals. Totes funcionen amb els dos adaptadors; posa-les a false per amagar-les.
  funcions: {
    compteDonant: true,       // editar dades, canviar contrasenya, descarregar i eliminar el compte
    gestioPersones: true,     // base de persones registrades (cerca, fitxa, CSV)
    gestioUniversitats: true,  // alta i edició d'universitats i del seu nombre d'estudiants
  },

  // --- Regles de la competició -------------------------------------------------
  regles: {
    puntsBase: 10,             // punts per la primera donació validada de cada curs
    litresPerDonacio: 0.45,    // estimació de litres per donació validada
    diesEntreDonacions: 60,    // interval mínim orientatiu entre donacions
    iniciCursMes: 9,           // el curs acadèmic comença al setembre
    puntuacioPer: 1000,        // la puntuació es calcula per cada N estudiants
  },

  // --- Colors (opcional): se sobreescriuen les variables CSS ----------------
  // Comprova que el text conserva un contrast de 4,5:1 si els canvies.
  tema: {
    // "--sang": "#C8102E",
    // "--granat": "#5B0818",
  },

  // --- Mode demostració ----------------------------------------------------------
  // Els botons d'accés ràpid surten amb dades locals i amb el servidor arrencat amb el perfil «demo»
  // (server/demo.ps1), que crea aquests mateixos comptes. «permetReiniciar» i «sembrarDades» només
  // afecten les dades locals.
  demo: {
    mostrarComptes: true,       // botons d'accés ràpid a la pàgina d'entrada
    permetReiniciar: true,      // enllaç «Reinicia les dades» al peu de pàgina
    sembrarDades: true,         // carrega estudiants i donacions fictícies
    // Comptes compartits de l'equip (vegeu CREDENCIALS.md). Han de coincidir amb server/.../DemoDataSeeder.java.
    compteEstudiant: { email: "estudiant@campusvida.cat", contrasenya: "estudiant2026" },
    compteAdmin:     { email: "admin@campusvida.cat", contrasenya: "admin2026" },
  },
};
