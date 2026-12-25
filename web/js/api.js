// ===================================================
// CAMPUS QUE DONEN VIDA — js/api.js
// Capa d'accés a dades. Les pàgines NOMÉS parlen amb `API`.
// ===================================================
//
// Hi ha dos adaptadors amb exactament la mateixa interfície (tot asíncron):
//   - local  : usa js/data.js i el localStorage (demostració sense servidor).
//   - remote : crida l'API REST del servidor (esborrany provisional, encara per definir).
// S'escull amb CDV_CONFIG.adapter. Passar de l'un a l'altre no obliga a
// tocar cap pàgina: totes ja gestionen càrrega, errors i estats buits.
//
// Convencions
//   - Els mètodes retornen dades o llancen ApiError(missatge, codi, camp).
//   - Els missatges d'ApiError ja són aptes per mostrar a la persona usuària.
//   - La contrasenya mai surt de l'adaptador (cap objecte porta el hash).
// ===================================================

class ApiError extends Error {
  constructor(missatge, codi = "error", camp = null) {
    super(missatge);
    this.codi = codi;   // 'credencials' | 'no-autenticat' | 'prohibit' | 'validacio' | 'interval' | 'xarxa' | 'servidor' | ...
    this.camp = camp;   // nom del camp del formulari afectat, si n'hi ha
  }
}


/* =====================================================
   ADAPTADOR LOCAL (localStorage)
   ===================================================== */

const adaptadorLocal = (() => {

  const sense = o => { if (!o) return o; const c = { ...o }; delete c.contrasenyaHash; return c; };
  const espera = (ms = 60) => new Promise(r => setTimeout(r, ms));      // deixa veure els estats de càrrega
  const requereix = tipus => {
    const u = getUsuari();
    if (!u) throw new ApiError("Cal iniciar sessió.", "no-autenticat");
    if (tipus && u.tipus !== tipus) throw new ApiError("No tens permís per fer això.", "prohibit");
    return u;
  };
  const validaCorreu = c => /^\S+@\S+\.\S+$/.test(String(c).trim());

  function enriqueix(d) {
    const e = getEstudiants().find(x => x.id === d.estudiantId);
    return {
      ...d,
      estudiant: e ? sense(e) : null,
      universitat: e ? getUniversitat(e.universitatId) : null,
      campanya: d.campanyaId ? getCampanyes().find(c => c.id === d.campanyaId) || null : null,
      punt: getPunt(d.puntId) || null,
    };
  }

  // Avisa si fa menys dies de l'interval mínim des de l'última donació (sempre validada)
  function comprovaInterval(estudiantId, data) {
    const ultima = getDonacions().filter(d => d.estudiantId === estudiantId && d.data <= data)
      .sort((a, b) => b.data.localeCompare(a.data))[0];
    if (!ultima) return;
    const propera = afegirDies(ultima.data, DIES_ENTRE_DONACIONS);
    if (data < propera) {
      throw new ApiError(`Entre donació i donació han de passar almenys ${DIES_ENTRE_DONACIONS} dies. La darrera és del ${formatData(ultima.data)}; podràs tornar a donar a partir del ${formatData(propera)}.`, "interval");
    }
  }

  return {
    mode: "local",

    // ----- Sessió ---------------------------------------------------------------
    async sessio() { await espera(20); const u = getUsuari(); return u ? sense(u) : null; },

    async entrar(email, contrasenya) {
      await espera();
      const r = iniciarSessio(email, contrasenya);
      if (!r.ok) throw new ApiError("El correu o la contrasenya no són correctes.", "credencials", "contrasenya");
      return sense(getUsuari());
    },

    async registrar(dades) {
      await espera();
      if (!dades.nom?.trim()) throw new ApiError("Escriu el teu nom.", "validacio", "nom");
      if (!dades.cognom?.trim()) throw new ApiError("Escriu els teus cognoms.", "validacio", "cognom");
      if (!validaCorreu(dades.email)) throw new ApiError("El correu no sembla vàlid. Exemple: nom@universitat.cat", "validacio", "email");
      if (!getUniversitat(dades.universitatId)) throw new ApiError("Selecciona la universitat que representaràs.", "validacio", "universitat");
      if ((dades.contrasenya || "").length < 8) throw new ApiError("La contrasenya ha de tenir almenys 8 caràcters.", "validacio", "contrasenya");
      const r = registrarEstudiant(dades);
      if (!r.ok) throw new ApiError(r.error, "validacio", r.camp);
      return sense(getUsuari());
    },

    async sortir() { tancarSessio(); },

    // Sempre respon el mateix, existeixi o no el compte (evita revelar quins correus hi ha registrats)
    async recuperarContrasenya(email) {
      await espera(200);
      if (!validaCorreu(email)) throw new ApiError("El correu no sembla vàlid.", "validacio", "email");
    },

    async restablirContrasenya() {
      throw new ApiError("En mode demostració no es poden restablir contrasenyes: no hi ha correu.", "no-disponible");
    },

    async guanyadores() { return GUANYADORES_ANTERIORS; },

    async esDemo() { return true; },

    // Pantalla simulada del punt de donació (codi-exemple.html): el codi es calcula aquí mateix
    async codiPunt(puntId) {
      return { codi: await totpCodi(SECRETS_DEMO[puntId]), segonsRestants: totpSegonsRestants() };
    },

    // ----- Dades públiques ------------------------------------------------------
    async universitats() { await espera(); return getUniversitats(); },
    async campanyes()    { await espera(); return getCampanyes().sort((a, b) => a.dataInici.localeCompare(b.dataInici)); },
    async punts()        { await espera(); return PUNTS_DONACIO; },
    async classificacio(curs) { await espera(); return { curs: curs || cursPerDefecte(), files: calcularClassificacio(curs || cursPerDefecte()), actualitzat: new Date().toISOString() }; },
    async generals()     { await espera(); return estadistiquesGenerals(); },

    // ----- Persona donant ---------------------------------------------------------
    async perfil() {
      await espera();
      const u = requereix("estudiant");
      const donacions = getDonacions().filter(d => d.estudiantId === u.id)
        .sort((a, b) => b.data.localeCompare(a.data) || b.id - a.id).map(enriqueix);
      const cls = calcularClassificacio();
      return { usuari: sense(u), universitat: getUniversitat(u.universitatId), donacions, classificacio: cls.find(c => c.id === u.universitatId), curs: cursPerDefecte() };
    },

    async previsio(data) {
      const u = requereix("estudiant");
      return { primera: seraPrimeraDelCurs(u.id, data), campanya: campanyaPerData(data) };
    },

    async registrarDonacio({ puntId, codi }) {
      await espera();
      const u = requereix("estudiant");
      const data = avui();
      if (!getPunt(puntId)) throw new ApiError("Selecciona on has donat.", "validacio", "punt");
      if (!(await totpCodisValids(SECRETS_DEMO[puntId])).includes(String(codi).trim())) {
        throw new ApiError("El codi no és correcte o ha caducat.", "codi-incorrecte", "codi");
      }
      comprovaInterval(u.id, data);
      return enriqueix(registrarDonacio({ estudiantId: u.id, data, puntId }));
    },

    async actualitzarPerfil({ nom, cognom, universitatId }) {
      await espera();
      const u = requereix("estudiant");
      if (!nom?.trim()) throw new ApiError("Escriu el teu nom.", "validacio", "nom");
      if (!cognom?.trim()) throw new ApiError("Escriu els teus cognoms.", "validacio", "cognom");
      const llista = getEstudiants(), e = llista.find(x => x.id === u.id);
      if (universitatId && universitatId !== e.universitatId) {
        if (getDonacions().some(d => d.estudiantId === u.id && d.validada)) {
          throw new ApiError("No pots canviar d'universitat un cop tens donacions validades: els punts ja compten per a l'actual.", "validacio", "universitat");
        }
        if (!getUniversitat(universitatId)) throw new ApiError("Universitat no vàlida.", "validacio", "universitat");
        e.universitatId = universitatId;
      }
      e.nom = nom.trim(); e.cognom = cognom.trim();
      guardarEstudiants(llista);
      return sense(e);
    },

    async canviarContrasenya({ actual, nova }) {
      await espera();
      const u = requereix("estudiant");
      const llista = getEstudiants(), e = llista.find(x => x.id === u.id);
      if (e.contrasenyaHash !== hashContrasenya(actual || "")) throw new ApiError("La contrasenya actual no és correcta.", "credencials", "actual");
      if ((nova || "").length < 8) throw new ApiError("La nova contrasenya ha de tenir almenys 8 caràcters.", "validacio", "nova");
      e.contrasenyaHash = hashContrasenya(nova);
      guardarEstudiants(llista);
    },

    async exportarMevesDades() {
      await espera();
      const p = await this.perfil();
      return { exportatEl: new Date().toISOString(), persona: p.usuari, universitat: p.universitat,
               donacions: p.donacions.map(d => ({ data: d.data, validada: d.validada, litres: d.litres, punts: d.puntsGenerats, punt: d.punt?.nom || null, campanya: d.campanya?.nom || null })) };
    },

    async eliminarCompte() {
      await espera();
      const u = requereix("estudiant");
      guardarEstudiants(getEstudiants().filter(e => e.id !== u.id));
      guardarDonacions(getDonacions().filter(d => d.estudiantId !== u.id));
      recalcularPunts();
      tancarSessio();
    },

    // ----- Personal del Banc de Sang ------------------------------------------------
    async estudiants({ q = "", universitatId = null, pagina = 1, mida = 15, ordre = "cognom", direccio = "asc" } = {}) {
      await espera();
      requereix("admin");
      const don = getDonacions();
      const norm = s => String(s).toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "");
      const text = norm(q);
      let files = getEstudiants().map(e => {
        const meves = don.filter(d => d.estudiantId === e.id && d.validada);
        const uni = getUniversitat(e.universitatId);
        return { ...sense(e), universitatSigla: uni?.sigla || "-", universitatNom: uni?.nom || "-", donacions: meves.length,
                 ultimaDonacio: meves.map(d => d.data).sort().pop() || null };
      });
      if (text) files = files.filter(f => norm(`${f.nom} ${f.cognom} ${f.email}`).includes(text));
      if (universitatId) files = files.filter(f => f.universitatId === universitatId);
      const dir = direccio === "desc" ? -1 : 1;
      files.sort((a, b) => {
        const x = a[ordre], y = b[ordre];
        const r = typeof x === "number" && typeof y === "number" ? x - y : String(x ?? "").localeCompare(String(y ?? ""), "ca");
        return r * dir;
      });
      const total = files.length;
      return { total, pagina, mida, items: files.slice((pagina - 1) * mida, pagina * mida) };
    },

    async detallEstudiant(id) {
      await espera();
      requereix("admin");
      const e = getEstudiants().find(x => x.id === id);
      if (!e) throw new ApiError("Persona no trobada.", "no-trobat");
      return { estudiant: sense(e), universitat: getUniversitat(e.universitatId),
               donacions: getDonacions().filter(d => d.estudiantId === id).sort((a, b) => b.data.localeCompare(a.data)).map(enriqueix) };
    },

    // CSV compatible amb Excel (separador «;», BOM) i protegit contra injecció de fórmules
    async exportarEstudiantsCsv() {
      await espera();
      requereix("admin");
      const net = v => { let t = String(v ?? ""); if (/^[=+\-@\t\r]/.test(t)) t = "'" + t; return '"' + t.replace(/"/g, '""') + '"'; };
      const don = getDonacions().filter(d => d.validada);
      const files = getEstudiants().map(e => {
        const uni = getUniversitat(e.universitatId);
        return [e.nom, e.cognom, e.email, uni?.nom, e.dataRegistre, don.filter(d => d.estudiantId === e.id).length].map(net).join(";");
      });
      return "﻿" + ["Nom;Cognoms;Correu;Universitat;Data d'alta;Donacions validades", ...files].join("\r\n");
    },

    // Retira una donació: desapareix del perfil i de les classificacions, i l'interval es torna a calcular sense ella.
    // recalcularPunts() fa que, si era la que puntuava, la següent del mateix curs passi a puntuar.
    async retirarDonacio(id) {
      await espera();
      requereix("admin");
      const llista = getDonacions();
      if (!llista.some(d => d.id === id)) throw new ApiError("Donació no trobada.", "no-trobat");
      guardarDonacions(llista.filter(d => d.id !== id));
      recalcularPunts();
    },

    async crearCampanya({ nom, dataInici, dataFi, multiplicador, descripcio }) {
      await espera();
      requereix("admin");
      if (!nom?.trim()) throw new ApiError("Escriu el nom de la campanya.", "validacio", "nom");
      if (!dataInici) throw new ApiError("Indica la data d'inici.", "validacio", "inici");
      if (!dataFi) throw new ApiError("Indica la data de fi.", "validacio", "fi");
      if (dataFi < dataInici) throw new ApiError("La data de fi ha de ser igual o posterior a la d'inici.", "validacio", "fi");
      if (!(multiplicador >= 1 && multiplicador <= 5)) throw new ApiError("El multiplicador ha de ser entre 1 i 5.", "validacio", "mult");
      const llista = getCampanyes();
      const nova = { id: nouId(llista), nom: nom.trim(), dataInici, dataFi, multiplicador, activa: true, descripcio: (descripcio || "").trim() };
      llista.push(nova);
      guardarCampanyes(llista);
      return nova;
    },

    async canviarEstatCampanya(id, activa) {
      await espera();
      requereix("admin");
      const llista = getCampanyes(), c = llista.find(x => x.id === id);
      if (!c) throw new ApiError("Campanya no trobada.", "no-trobat");
      c.activa = !!activa;
      guardarCampanyes(llista);
      recalcularPunts();
      return c;
    },

    async desarUniversitat({ id = null, nom, sigla, ciutat, numEstudiants }) {
      await espera();
      requereix("admin");
      if (!nom?.trim()) throw new ApiError("Escriu el nom de la universitat.", "validacio", "nom");
      if (!sigla?.trim()) throw new ApiError("Escriu la sigla.", "validacio", "sigla");
      if (!(numEstudiants > 0)) throw new ApiError("El nombre d'estudiants ha de ser més gran que zero.", "validacio", "numEstudiants");
      const llista = getUniversitats();
      let u = id ? llista.find(x => x.id === id) : null;
      if (u) Object.assign(u, { nom: nom.trim(), sigla: sigla.trim(), ciutat: (ciutat || "").trim(), numEstudiants: Math.round(numEstudiants) });
      else { u = { id: nouId(llista), nom: nom.trim(), sigla: sigla.trim(), ciutat: (ciutat || "").trim(), numEstudiants: Math.round(numEstudiants) }; llista.push(u); }
      escriure("universitats", llista);
      return u;
    },

    async estadistiques() {
      await espera();
      requereix("admin");
      const curs = cursPerDefecte();
      const validades = getDonacions().filter(d => d.validada);
      const perMes = {};
      validades.forEach(d => { const m = d.data.slice(0, 7); perMes[m] = (perMes[m] || 0) + 1; });
      const perCampanya = [{ nom: "Sense campanya", n: validades.filter(d => !d.campanyaId).length }]
        .concat(getCampanyes().map(c => ({ nom: c.nom, n: validades.filter(d => d.campanyaId === c.id).length })));
      return { curs, generals: estadistiquesGenerals(), perUniversitat: calcularClassificacio(curs), perCampanya,
               perMes: Object.keys(perMes).sort().map(m => ({ mes: m, n: perMes[m] })) };
    },

    reiniciar() { reiniciarDemo(); },
  };
})();


/* =====================================================
   ADAPTADOR REMOT (API REST del servidor)
   ===================================================== */

const adaptadorRemot = (() => {
  const base = (CDV_CONFIG.apiBase || "/api").replace(/\/$/, "");

  // El servidor protegeix les peticions que canvien dades amb un token CSRF lligat a la sessió.
  // Es demana un cop i es reutilitza; s'oblida quan la sessió canvia (entrar, registrar, sortir).
  let csrf = null;
  async function tokenCsrf() {
    if (csrf) return csrf;
    const r = await fetch(base + "/auth/csrf", { credentials: "include", headers: { "Accept": "application/json" } });
    if (!r.ok) throw new Error("csrf");
    const d = await r.json();
    csrf = { capcalera: d.headerName, valor: d.token };
    return csrf;
  }
  const canviaSessio = ruta => ["/auth/login", "/auth/registre", "/auth/logout"].includes(ruta);

  async function peticio(metode, ruta, cos, { text = false } = {}, reintent = false) {
    const mutadora = !["GET", "HEAD"].includes(metode);
    let resposta;
    try {
      const capcaleres = { "Accept": text ? "text/csv" : "application/json", ...(cos ? { "Content-Type": "application/json" } : {}) };
      if (mutadora) { const t = await tokenCsrf(); capcaleres[t.capcalera] = t.valor; }
      resposta = await fetch(base + ruta, {
        method: metode, credentials: "include", headers: capcaleres,
        body: cos ? JSON.stringify(cos) : undefined,
      });
    } catch (e) {
      throw new ApiError("No s'ha pogut connectar amb el servidor. Comprova la connexió i torna-ho a provar.", "xarxa");
    }
    if (mutadora && canviaSessio(ruta)) csrf = null;
    // Token caducat (p. ex. sessió reiniciada pel servidor): se'n demana un de nou i es reintenta un cop.
    if (mutadora && resposta.status === 403 && !reintent) { csrf = null; return peticio(metode, ruta, cos, { text }, true); }
    if (text && resposta.ok) return resposta.text();
    let dades = null;
    try { dades = await resposta.json(); } catch (e) { /* sense cos */ }
    if (!resposta.ok) {
      const codi = resposta.status === 401 ? "no-autenticat" : resposta.status === 403 ? "prohibit" : resposta.status === 404 ? "no-trobat"
        : resposta.status === 409 ? (dades?.codi || "interval") : resposta.status === 422 ? "validacio" : "servidor";
      throw new ApiError(dades?.error || "El servidor ha tornat un error. Torna-ho a provar d'aquí a un moment.", dades?.codi || codi, dades?.camp || null);
    }
    return dades;
  }
  const q = obj => { const p = new URLSearchParams(); Object.entries(obj).forEach(([k, v]) => { if (v !== null && v !== undefined && v !== "") p.set(k, v); }); const s = p.toString(); return s ? "?" + s : ""; };

  return {
    mode: "remote",
    sessio: () => peticio("GET", "/auth/me").catch(e => { if (e.codi === "no-autenticat") return null; throw e; }),
    entrar: (email, contrasenya) => peticio("POST", "/auth/login", { email, contrasenya }),
    registrar: dades => peticio("POST", "/auth/registre", dades),
    sortir: () => peticio("POST", "/auth/logout"),
    recuperarContrasenya: email => peticio("POST", "/auth/recuperar", { email }),
    restablirContrasenya: dades => peticio("POST", "/auth/restablir", dades),
    guanyadores: () => peticio("GET", "/guanyadores"),
    // Només respon si el servidor té dades de demostració (perfil «demo»); si no, 404.
    esDemo: () => peticio("GET", "/demo").then(r => !!(r && r.demo)).catch(() => false),
    // El servidor de demo dona el codi: així la pàgina funciona en qualsevol dispositiu de la xarxa
    // (el navegador només calcula el codi en localhost o HTTPS).
    codiPunt: puntId => peticio("GET", `/demo/codi/${puntId}`),

    universitats: () => peticio("GET", "/universitats"),
    campanyes: () => peticio("GET", "/campanyes"),
    punts: () => peticio("GET", "/punts"),
    classificacio: curs => peticio("GET", "/classificacio" + q({ curs })),
    generals: () => peticio("GET", "/estadistiques/generals"),

    perfil: () => peticio("GET", "/me"),
    previsio: data => peticio("GET", "/me/previsio" + q({ data })),
    registrarDonacio: dades => peticio("POST", "/donacions", dades),
    actualitzarPerfil: dades => peticio("PATCH", "/me", dades),
    canviarContrasenya: dades => peticio("POST", "/me/contrasenya", dades),
    exportarMevesDades: () => peticio("GET", "/me/exportacio"),
    eliminarCompte: () => peticio("DELETE", "/me"),

    estudiants: opts => peticio("GET", "/estudiants" + q(opts || {})),
    detallEstudiant: id => peticio("GET", `/estudiants/${id}`),
    exportarEstudiantsCsv: () => peticio("GET", "/estudiants/exportacio.csv", null, { text: true }),
    retirarDonacio: id => peticio("DELETE", `/donacions/${id}`),
    crearCampanya: dades => peticio("POST", "/campanyes", dades),
    canviarEstatCampanya: (id, activa) => peticio("PATCH", `/campanyes/${id}`, { activa }),
    desarUniversitat: dades => dades.id ? peticio("PUT", `/universitats/${dades.id}`, dades) : peticio("POST", "/universitats", dades),
    estadistiques: () => peticio("GET", "/estadistiques"),
    reiniciar() { /* no aplica en remot */ },
  };
})();


/* =====================================================
   FAÇANA I TEMPS REAL
   ===================================================== */

// Amb adapter "auto" es comença amb el remot; nav.js comprova en arrencar si hi ha servidor i, si no n'hi ha
// (per exemple, servint web/ amb un servidor estàtic), canvia al local abans que cap pàgina faci servir l'API.
let API = (CDV_CONFIG.adapter === "local" ? adaptadorLocal : adaptadorRemot);

async function triaAdaptador() {
  if (CDV_CONFIG.adapter !== "auto") return;
  let servidor = false;
  if (location.protocol !== "file:") try {   // obert amb doble clic (file://) no hi ha cap servidor a consultar
    const r = await fetch((CDV_CONFIG.apiBase || "/api").replace(/\/$/, "") + "/health", { headers: { "Accept": "application/json" } });
    servidor = r.ok && (r.headers.get("content-type") || "").includes("json");
  } catch (e) { /* sense servidor */ }
  CDV_CONFIG.adapter = servidor ? "remote" : "local";
  API = servidor ? adaptadorRemot : adaptadorLocal;
}

// Subscripció a canvis de dades (classificació en directe, etc.). Retorna una funció per cancel·lar.
//   - local : avisa quan canvia el localStorage (aquesta pestanya o una altra).
//   - remote: consulta periòdicament mentre la pestanya és visible.
// El callback no s'executa més d'un cop cada 800 ms.
function subscriu(callback) {
  let espera = null;
  const avisa = () => { if (espera) return; espera = setTimeout(() => { espera = null; callback(); }, 800); };

  if (API.mode === "local") {
    const alStorage = e => { if (!e.key || e.key.startsWith("cdv2_")) avisa(); };
    window.addEventListener("storage", alStorage);
    window.addEventListener("cdv:canvi", avisa);
    return () => { window.removeEventListener("storage", alStorage); window.removeEventListener("cdv:canvi", avisa); };
  }
  const ms = Math.max(3, CDV_CONFIG.pollingSegons || 10) * 1000;
  const id = setInterval(() => { if (!document.hidden) callback(); }, ms);
  const alVeure = () => { if (!document.hidden) avisa(); };
  document.addEventListener("visibilitychange", alVeure);
  return () => { clearInterval(id); document.removeEventListener("visibilitychange", alVeure); };
}
adaptadorLocal.subscriu = adaptadorRemot.subscriu = subscriu;
