// ===================================================
// CAMPUS QUE DONEN VIDA — js/data.js
// Model de dades, regles de negoci i sessió (prototip)
// ===================================================
//
// El model segueix el diagrama de classes i l'entitat-relació del PDF
// «P104 Anàlisi i disseny»:
//   Universitat   { id, nom, sigla, ciutat, numEstudiants }
//   Estudiant     { id, nom, cognom, email, contrasenyaHash, dataRegistre, universitatId }
//   Administrador { id, nom, email, contrasenyaHash, rol }
//   Donacio       { id, data, litres, puntsGenerats, validada, estudiantId,
//                   administradorId (opcional), campanyaId (opcional), puntId }
//   Campanya      { id, nom, dataInici, dataFi, multiplicador, activa, descripcio }
//   Classificació → classe calculada: calcularClassificacio()
//
// REGLA CLAU (fitxa de concepte): només la primera donació validada de cada
// estudiant durant el curs genera puntuació competitiva; les següents
// només aporten litres. Vegeu recalcularPunts().
//
// El prototip no té servidor: tot es desa al localStorage (claus «cdv2_»).
// ===================================================

// Les regles surten de js/config.js
const CFG = window.CDV_CONFIG;
const PUNTS_BASE_DONACIO = CFG.regles.puntsBase;
const LITRES_PER_DONACIO = CFG.regles.litresPerDonacio;
const DIES_ENTRE_DONACIONS = CFG.regles.diesEntreDonacions;

// --- Dades de demostració -----------------------------------------------

// Xifres d'estudiants orientatives, només per a la demostració.
const UNIVERSITATS_INICIALS = [
  { id: 1,  nom: "Universitat de Barcelona",            sigla: "UB",     ciutat: "Barcelona", numEstudiants: 60000 },
  { id: 2,  nom: "Universitat Autònoma de Barcelona",   sigla: "UAB",    ciutat: "Bellaterra", numEstudiants: 40000 },
  { id: 3,  nom: "Universitat Politècnica de Catalunya", sigla: "UPC",   ciutat: "Barcelona", numEstudiants: 30000 },
  { id: 4,  nom: "Universitat Pompeu Fabra",            sigla: "UPF",    ciutat: "Barcelona", numEstudiants: 15000 },
  { id: 5,  nom: "Universitat de Girona",               sigla: "UdG",    ciutat: "Girona",    numEstudiants: 16000 },
  { id: 6,  nom: "Universitat de Lleida",               sigla: "UdL",    ciutat: "Lleida",    numEstudiants: 11000 },
  { id: 7,  nom: "Universitat Rovira i Virgili",        sigla: "URV",    ciutat: "Tarragona", numEstudiants: 14000 },
  { id: 8,  nom: "Universitat Oberta de Catalunya",     sigla: "UOC",    ciutat: "Barcelona", numEstudiants: 70000 },
  { id: 9,  nom: "Universitat de Vic - UCC",            sigla: "UVic",   ciutat: "Vic",       numEstudiants: 9000  },
  { id: 10, nom: "Universitat Ramon Llull",             sigla: "URL",    ciutat: "Barcelona", numEstudiants: 20000 },
  { id: 11, nom: "Universitat Internacional de Catalunya", sigla: "UIC", ciutat: "Sant Cugat", numEstudiants: 5000 },
  { id: 12, nom: "Universitat Abat Oliba CEU",          sigla: "UAO",    ciutat: "Barcelona", numEstudiants: 2000  },
  { id: 13, nom: "Universitat TecnoCampus",             sigla: "TCM",    ciutat: "Mataró",    numEstudiants: 4500  },
];

const CAMPANYES_INICIALS = [
  { id: 1, nom: "Campanya de tardor", dataInici: "2026-10-01", dataFi: "2026-10-31", multiplicador: 1.5, activa: true,
    descripcio: "Primera campanya del curs als campus." },
  { id: 2, nom: "Campanya de novembre", dataInici: "2026-11-01", dataFi: "2026-11-30", multiplicador: 2.0, activa: true,
    descripcio: "Doble de punts per a la primera donació del curs." },
  { id: 3, nom: "Campanya d'hivern", dataInici: "2026-12-01", dataFi: "2026-12-20", multiplicador: 1.5, activa: true,
    descripcio: "Abans de les vacances de Nadal, quan més falta fa la sang." },
  { id: 4, nom: "Campanya de primavera", dataInici: "2027-04-12", dataFi: "2027-04-26", multiplicador: 1.5, activa: true,
    descripcio: "Reforç de primavera, abans dels exàmens finals." },
];

// Centres on es pot donar (demostració). Cal confirmar horaris al web oficial del BST.
const PUNTS_DONACIO = [
  { id: 1, nom: "Hospital del Mar",        tipus: "Hospital",   adreca: "Pg. Marítim de la Barceloneta 25-29, Barcelona", horari: "De dilluns a divendres, 8:00-14:00" },
  { id: 2, nom: "Hospital Vall d'Hebron",  tipus: "Hospital",   adreca: "Pg. de la Vall d'Hebron 119-129, Barcelona",    horari: "De dilluns a divendres, 8:00-20:00" },
  { id: 3, nom: "Banc de Sang de Mataró",  tipus: "Centre fix", adreca: "C. de Churruca 35, Mataró",                     horari: "De dilluns a divendres, 9:00-13:00" },
  { id: 4, nom: "Hospital Josep Trueta",   tipus: "Hospital",   adreca: "Av. de França s/n, Girona",                     horari: "De dilluns a divendres, 8:30-13:30" },
  { id: 5, nom: "Autobús mòbil al campus", tipus: "Unitat mòbil", adreca: "Campus universitari (segons campanya)",       horari: "Durant les campanyes" },
];

const NOMS = ["Anna","Marc","Sara","Joan","Laura","Pau","Marta","Àlex","Núria","Jordi","Clara","Arnau","Júlia","Biel","Carla","Oriol","Mireia","Pol","Aina","Roger"];
const COGNOMS = ["Garcia","Puig","Vidal","Ferrer","Soler","Mas","Roca","Serra","Pons","Camps","Font","Vila","Costa","Bosch","Sala","Prat"];

// Generador pseudoaleatori determinista perquè la demo sigui sempre igual.
function crearGenerador(llavor) {
  let s = llavor;
  return () => { s = (s * 1664525 + 1013904223) % 4294967296; return s / 4294967296; };
}

function dataIso(any, mes, dia) {
  return `${any}-${String(mes).padStart(2, "0")}-${String(dia).padStart(2, "0")}`;
}

// Contrasenya de les comptes demo (només en prototip)
const COMPTE_DEMO_ESTUDIANT = CFG.demo.compteEstudiant;
const COMPTE_DEMO_ADMIN     = CFG.demo.compteAdmin;

function generarDadesDemo() {
  const rnd = crearGenerador(7);
  const alta = [22, 18, 16, 14, 12, 8, 11, 10, 9, 9, 6, 3, 30]; // estudiants registrats per universitat
  const estudiants = [];
  const donacions = [];
  let idE = 1, idD = 1;

  // Part de les persones registrades encara no ha donat: la participació varia d'una universitat a l'altra.
  const participacio = [0.62, 0.55, 0.7, 0.8, 0.5, 0.75, 0.6, 0.45, 0.85, 0.65, 0.7, 0.67, 0.9];
  // Campanya activa en una data (la mateixa regla que en registrar una donació)
  const campanyaDe = data => (CAMPANYES_INICIALS.find(c => c.dataInici <= data && data <= c.dataFi) || {}).id || null;
  const dona = (estudiantId, data, puntId) => donacions.push({ id: idD++, data, litres: LITRES_PER_DONACIO, puntsGenerats: 0,
    validada: true, estudiantId, administradorId: 1, campanyaId: campanyaDe(data), puntId });

  // Compte compartit (CREDENCIALS.md): Nil Exemple, TecnoCampus. Comença sense donacions, així que la primera suma
  // punts; el personal la pot retirar des de «Persones» per tornar-ho a provar.
  estudiants.push({
    id: idE++, nom: "Nil", cognom: "Exemple", email: COMPTE_DEMO_ESTUDIANT.email,
    contrasenyaHash: hashContrasenya(COMPTE_DEMO_ESTUDIANT.contrasenya),
    dataRegistre: "2026-09-08", universitatId: 13,
  });

  alta.forEach((quants, idx) => {
    for (let k = 0; k < quants; k++) {
      const nom = NOMS[Math.floor(rnd() * NOMS.length)];
      const cognom = COGNOMS[Math.floor(rnd() * COGNOMS.length)];
      const id = idE++;
      const registre = dataIso(2026, 9, 1 + Math.floor(rnd() * 14));   // 1 → 14 de setembre
      estudiants.push({
        id, nom, cognom, email: `estudiant${id}@demo.cat`,
        contrasenyaHash: null,          // persona fictícia: no pot iniciar sessió
        dataRegistre: registre, universitatId: idx + 1,
      });
      if (rnd() > participacio[idx]) continue;         // registrada, però encara no ha donat
      if (id % 7 === 0) {
        // Només una donació, feta al novembre
        dona(id, dataIso(2026, 11, 3 + Math.floor(rnd() * 3)), 5);
      } else if (id % 5 === 1) {
        // Dues donacions validades al curs, separades com a mínim 60 dies: només la primera suma punts
        dona(id, registre, 5);
        dona(id, afegirDies(registre, 60 + Math.floor(rnd() * 4)), 5);
      } else {
        const dia = 15 + Math.floor(rnd() * 44);          // 15 set → 27 oct
        const mes = dia > 30 ? 10 : 9, d = dia > 30 ? dia - 30 : dia;
        dona(id, dataIso(2026, mes, d), 1 + Math.floor(rnd() * 5));
      }
    }
  });

  const administradors = [{
    id: 1, nom: "Personal del BST", email: COMPTE_DEMO_ADMIN.email,
    contrasenyaHash: hashContrasenya(COMPTE_DEMO_ADMIN.contrasenya), rol: "validador",
  }];
  return { estudiants, donacions, administradors };
}


// --- Utilitats -------------------------------------------------------------

// Logo de cada universitat (img/universitats/<sigla en minúscula>.<ext>)
const LOGOS_UNI = { UB: "svg", UAB: "png", UPC: "svg", UPF: "jpg", UdG: "png", UdL: "svg", URV: "png",
  UOC: "svg", UVic: "png", URL: "png", UIC: "jpg", UAO: "png", TCM: "png" };
// Guanyadores de cursos anteriors (dades de demostració; més endavant vindran de la base de dades).
// { curs, universitatId } -> id de UNIVERSITATS_INICIALS
const GUANYADORES_ANTERIORS = [
  { curs: "2023-2024", universitatId: 2 },
  { curs: "2024-2025", universitatId: 1 },
  { curs: "2025-2026", universitatId: 2 },
];
// Insígnia de trofeu per a les universitats que han guanyat en cursos anteriors (buit si no n'han guanyat cap)
function insigniaGuanyadora(universitatId) {
  const cursos = GUANYADORES_ANTERIORS.filter(g => g.universitatId === universitatId).map(g => g.curs);
  if (!cursos.length) return "";
  const text = "Guanyadora " + (cursos.length > 1 ? "els cursos " : "el curs ") + cursos.join(", ");
  return ` <span class="insignia-guanyadora" title="${esc(text)}" aria-label="${esc(text)}">🏆${cursos.length > 1 ? " ×" + cursos.length : ""}</span>`;
}
// Color de text de cada universitat, segons el seu logo (tons prou foscos per llegir-se sobre fons blanc)
const COLORS_UNI = { UB: "#287AC8", UAB: "#007A33", UPC: "#007BC0", UPF: "#B3123A", UdG: "#1B3A8C", UdL: "#710249", URV: "#8F1A1A",
  UOC: "#000078", UVic: "#C00018", URL: "#780030", UIC: "#0086C0", UAO: "#0030A8", TCM: "#B87800" };
function colorUni(sigla) { return COLORS_UNI[sigla] || "inherit"; }
function logoUni(sigla) {
  const ext = LOGOS_UNI[sigla];
  return ext ? `<img class="logo-uni" src="img/universitats/${esc(String(sigla).toLowerCase())}.${ext}" alt="" loading="lazy">` : "";
}

// Escapa text d'usuari abans d'inserir-lo com a HTML.
function esc(valor) {
  return String(valor ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}

// Hash simple (cyrb53) NOMÉS per al prototip. Una versió real faria servir bcrypt/argon2 al servidor.
function hashContrasenya(text) {
  let h1 = 0xdeadbeef, h2 = 0x41c6ce57;
  for (let i = 0; i < text.length; i++) {
    const ch = text.charCodeAt(i);
    h1 = Math.imul(h1 ^ ch, 2654435761);
    h2 = Math.imul(h2 ^ ch, 1597334677);
  }
  h1 = Math.imul(h1 ^ (h1 >>> 16), 2246822507) ^ Math.imul(h2 ^ (h2 >>> 13), 3266489909);
  h2 = Math.imul(h2 ^ (h2 >>> 16), 2246822507) ^ Math.imul(h1 ^ (h1 >>> 13), 3266489909);
  return "p1$" + (4294967296 * (2097151 & h2) + (h1 >>> 0)).toString(16);
}

function avui() {
  const d = new Date();
  return dataIso(d.getFullYear(), d.getMonth() + 1, d.getDate());
}

function formatData(iso) {
  if (!iso) return "-";
  const opcions = { day: "numeric", month: "short", year: "numeric" };
  // El servidor envia instants complets («2026-11-19T20:44:27Z»); les dates soles («2026-11-19») no tenen hora.
  if (iso.length > 10) return new Date(iso).toLocaleDateString("ca-ES", opcions);
  const [a, m, d] = iso.split("-").map(Number);
  return new Date(a, m - 1, d).toLocaleDateString("ca-ES", opcions);
}

function formatNum(n, decimals = 0) {
  return Number(n).toLocaleString("ca-ES", { minimumFractionDigits: decimals, maximumFractionDigits: decimals });
}

// Curs acadèmic: de setembre a agost. «2026-2027»
function cursDe(iso) {
  const [a, m] = iso.split("-").map(Number);
  const inici = m >= CFG.regles.iniciCursMes ? a : a - 1;
  return `${inici}-${inici + 1}`;
}

function afegirDies(iso, dies) {
  const [a, m, d] = iso.split("-").map(Number);
  const dt = new Date(a, m - 1, d + dies);
  return dataIso(dt.getFullYear(), dt.getMonth() + 1, dt.getDate());
}

// Interval entre donacions: el servidor aplica 2 mesos naturals; la demostració, els dies de config.js.
const textInterval = () => (API.mode === "local" ? `${DIES_ENTRE_DONACIONS} dies` : "2 mesos");
function properaDonacio(iso) {
  if (API.mode === "local") return afegirDies(iso, DIES_ENTRE_DONACIONS);
  const [a, m, d] = iso.slice(0, 10).split("-").map(Number);
  const ultimDia = new Date(a, m + 2, 0).getDate();      // 31 de desembre + 2 mesos = 28 o 29 de febrer
  const dt = new Date(a, m + 1, Math.min(d, ultimDia));
  return dataIso(dt.getFullYear(), dt.getMonth() + 1, dt.getDate());
}

function nouId(llista) {
  return llista.length ? Math.max(...llista.map(x => x.id)) + 1 : 1;
}


// --- Lectura i escriptura (localStorage) ----------------------------------

function llegir(clau, defecte) {
  try {
    const v = localStorage.getItem("cdv2_" + clau);
    return v ? JSON.parse(v) : defecte;
  } catch (e) { return defecte; }
}
function escriure(clau, valor) {
  try { localStorage.setItem("cdv2_" + clau, JSON.stringify(valor)); } catch (e) { /* mode privat */ }
  window.dispatchEvent(new Event("cdv:canvi"));   // avisa la pàgina actual (les altres pestanyes reben «storage»)
}

function inicialitzarDades() {
  if (llegir("versio", null) === 6) return;   // 6: comptes compartits de CREDENCIALS.md
  // Les dades es tornen a generar i els ids canvien de persona: una sessió antiga ja no és vàlida.
  try { localStorage.removeItem("cdv2_sessio"); } catch (e) { /* mode privat */ }
  const demo = generarDadesDemo();
  const sembra = CFG.demo.sembrarDades;
  escriure("universitats", UNIVERSITATS_INICIALS);
  escriure("campanyes", CAMPANYES_INICIALS);
  escriure("estudiants", sembra ? demo.estudiants : []);
  escriure("administradors", demo.administradors);
  escriure("donacions", sembra ? demo.donacions : []);
  escriure("versio", 6);
  recalcularPunts();
}

function reiniciarDemo() {
  ["versio","universitats","campanyes","estudiants","administradors","donacions","sessio"].forEach(c => {
    try { localStorage.removeItem("cdv2_" + c); } catch (e) {}
  });
  inicialitzarDades();
}

const getUniversitats   = () => llegir("universitats", []);
const getEstudiants     = () => llegir("estudiants", []);
const getAdministradors = () => llegir("administradors", []);
const getDonacions      = () => llegir("donacions", []);
const getCampanyes      = () => llegir("campanyes", []);
const guardarEstudiants = l => escriure("estudiants", l);
const guardarDonacions  = l => escriure("donacions", l);
const guardarCampanyes  = l => escriure("campanyes", l);

const getUniversitat = id => getUniversitats().find(u => u.id === id);
const getPunt        = id => PUNTS_DONACIO.find(p => p.id === id);


// --- Sessió -------------------------------------------------------------------

function getSessio() { return llegir("sessio", null); }

function getUsuari() {
  const s = getSessio();
  if (!s) return null;
  if (s.tipus === "admin") {
    const a = getAdministradors().find(x => x.id === s.id);
    return a ? { tipus: "admin", ...a } : null;
  }
  const e = getEstudiants().find(x => x.id === s.id);
  return e ? { tipus: "estudiant", ...e } : null;
}

function iniciarSessio(email, contrasenya) {
  const correu = email.trim().toLowerCase();
  const h = hashContrasenya(contrasenya);
  const est = getEstudiants().find(e => e.email.toLowerCase() === correu && e.contrasenyaHash === h);
  if (est) { escriure("sessio", { tipus: "estudiant", id: est.id }); return { ok: true, tipus: "estudiant" }; }
  const adm = getAdministradors().find(a => a.email.toLowerCase() === correu && a.contrasenyaHash === h);
  if (adm) { escriure("sessio", { tipus: "admin", id: adm.id }); return { ok: true, tipus: "admin" }; }
  return { ok: false };
}

function tancarSessio() {
  try { localStorage.removeItem("cdv2_sessio"); } catch (e) {}
}

// CU01 — Registrar-se a la plataforma
function registrarEstudiant({ nom, cognom, email, contrasenya, universitatId }) {
  const estudiants = getEstudiants();
  const correu = email.trim().toLowerCase();
  if (estudiants.some(e => e.email.toLowerCase() === correu) ||
      getAdministradors().some(a => a.email.toLowerCase() === correu)) {
    return { ok: false, camp: "email", error: "Ja existeix un compte amb aquest correu. Inicia sessió o utilitza'n un altre." };
  }
  const nou = {
    id: nouId(estudiants), nom: nom.trim(), cognom: cognom.trim(), email: correu,
    contrasenyaHash: hashContrasenya(contrasenya),
    dataRegistre: avui(), universitatId,
  };
  estudiants.push(nou);
  guardarEstudiants(estudiants);
  escriure("sessio", { tipus: "estudiant", id: nou.id });
  return { ok: true };
}


// --- Campanyes ------------------------------------------------------------------

// 'en-curs' | 'propera' | 'finalitzada' | 'desactivada'
function estatCampanya(c, dia = avui()) {
  if (!c.activa) return "desactivada";
  if (dia < c.dataInici) return "propera";
  if (dia > c.dataFi) return "finalitzada";
  return "en-curs";
}

// Campanya que bonifica una donació feta en una data (només les actives)
function campanyaPerData(data, nomesActives = true) {
  return getCampanyes()
    .filter(c => (!nomesActives || c.activa) && data >= c.dataInici && data <= c.dataFi)
    .sort((a, b) => b.multiplicador - a.multiplicador)[0] || null;
}


// --- Regla de punts -----------------------------------------------------------------

// Només la primera donació validada de cada estudiant per curs genera punts.
// Les altres validades sumen litres però 0 punts. Es recalcula sempre sobre
// totes les donacions perquè el resultat no depengui de l'ordre de validació.
function recalcularPunts() {
  const donacions = getDonacions();
  const campanyes = getCampanyes();
  const primeres = new Set();
  const ordenades = [...donacions].sort((a, b) => a.data.localeCompare(b.data) || a.id - b.id);

  ordenades.forEach(d => {
    d.puntsGenerats = 0;
    if (!d.validada) return;
    const clau = d.estudiantId + "|" + cursDe(d.data);
    if (primeres.has(clau)) return;
    primeres.add(clau);
    const camp = d.campanyaId ? campanyes.find(c => c.id === d.campanyaId) : null;
    d.puntsGenerats = PUNTS_BASE_DONACIO * (camp ? camp.multiplicador : 1);
  });
  guardarDonacions(donacions);
}

// ¿Aquesta donació sumaria punts? (informatiu, abans de registrar-la)
function seraPrimeraDelCurs(estudiantId, data) {
  const curs = cursDe(data);
  return !getDonacions().some(d => d.validada && d.estudiantId === estudiantId && cursDe(d.data) === curs);
}

// CU06 — Registrar nova donació. Ja arriba validada: el codi del punt s'ha comprovat abans (api.js).
function registrarDonacio({ estudiantId, data, puntId }) {
  const donacions = getDonacions();
  const camp = campanyaPerData(data);
  const nova = {
    id: nouId(donacions), data, litres: LITRES_PER_DONACIO, puntsGenerats: 0, validada: true,
    estudiantId, administradorId: null, campanyaId: camp ? camp.id : null, puntId,
  };
  donacions.push(nova);
  guardarDonacions(donacions);
  recalcularPunts();
  return getDonacions().find(d => d.id === nova.id);
}


// --- Classificació (classe calculada) -----------------------------------------------

// Curs a mostrar: el curs d'avui si ja té donacions; si no, el darrer amb dades.
function cursPerDefecte() {
  const cursAvui = cursDe(avui());
  const cursos = [...new Set(getDonacions().map(d => cursDe(d.data)))].sort();
  if (cursos.includes(cursAvui) || cursos.length === 0) return cursAvui;
  return cursos[cursos.length - 1];
}

// puntuacio = punts totals per cada 1.000 estudiants de la universitat (proporcional)
function calcularClassificacio(curs = cursPerDefecte()) {
  const estudiants = getEstudiants();
  const validades = getDonacions().filter(d => d.validada && cursDe(d.data) === curs);

  const files = getUniversitats().map(u => {
    const ids = new Set(estudiants.filter(e => e.universitatId === u.id).map(e => e.id));
    const dU = validades.filter(d => ids.has(d.estudiantId));
    const puntsTotals = dU.reduce((s, d) => s + d.puntsGenerats, 0);
    return {
      id: u.id, nom: u.nom, sigla: u.sigla, ciutat: u.ciutat, numEstudiants: u.numEstudiants,
      registrats: ids.size,
      donants: dU.filter(d => d.puntsGenerats > 0).length,
      donacions: dU.length,
      puntsTotals,
      litresTotals: Math.round(dU.reduce((s, d) => s + d.litres, 0) * 100) / 100,
      puntuacio: Math.round((puntsTotals / u.numEstudiants) * CFG.regles.puntuacioPer * 100) / 100,
      posicio: 0,
    };
  });

  files.sort((a, b) => b.puntuacio - a.puntuacio || b.litresTotals - a.litresTotals || a.nom.localeCompare(b.nom, "ca"));
  files.forEach((f, i) => { f.posicio = i + 1; });
  return files;
}

function estadistiquesGenerals() {
  const donacions = getDonacions();
  const validades = donacions.filter(d => d.validada);
  return {
    estudiants: getEstudiants().length,
    universitats: getUniversitats().length,
    donacions: donacions.length,
    validades: validades.length,
    litres: Math.round(validades.reduce((s, d) => s + d.litres, 0) * 100) / 100,
  };
}


