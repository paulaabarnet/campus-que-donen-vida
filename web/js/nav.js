// ===================================================
// CAMPUS QUE DONEN VIDA — js/nav.js
// Capçalera, peu, icones, sessió i utilitats d'interfície comunes
// ===================================================
//
// Ordre de scripts a cada pàgina: config.js → data.js → api.js → nav.js
// Cada pàgina té <header id="main-nav"></header> i <footer id="peu"></footer>.
//
// Quan la sessió i la capçalera estan llestes, es dispara l'esdeveniment
// «cdv:llest» i la variable global USUARI conté la persona connectada
// (o null). Les pàgines escolten aquest esdeveniment per començar.
// ===================================================

let USUARI = null;

// Pàgines que només existeixen si la seva funció està activada a config.js
const PAGINES_PER_FUNCIO = { "usuaris.html": "gestioPersones", "universitats.html": "gestioUniversitats", "compte.html": "compteDonant" };
function bloquejaPaginaSiDesactivada() {
  const nom = location.pathname.split("/").pop();
  const funcio = PAGINES_PER_FUNCIO[nom];
  if (!funcio || (CDV_CONFIG.funcions || {})[funcio]) return false;
  const main = document.getElementById("contingut");
  if (main) main.innerHTML = `<div class="contenidor"><div class="avis-acces"><h1>Funció no disponible</h1><p>Aquesta part de la plataforma encara no està activada.</p><div class="accions"><a class="btn btn--primari" href="index.html">Torna a l'inici</a></div></div></div>`;
  return true;
}

// --- Tema i configuració -----------------------------------------------------------

Object.entries(CDV_CONFIG.tema || {}).forEach(([k, v]) => document.documentElement.style.setProperty(k, v));

// Substitueix <span data-cfg="organitzacio.nom"> pel valor de la config.
// Si el valor és buit, ho deixa marcat com a pendent perquè es completi.
function aplicaConfig(arrel = document) {
  arrel.querySelectorAll("[data-cfg]").forEach(el => {
    const valor = el.dataset.cfg.split(".").reduce((o, k) => (o ? o[k] : undefined), CDV_CONFIG);
    if (valor) { el.textContent = valor; el.removeAttribute("data-cfg"); }
    else { el.textContent = "[" + (el.dataset.pendent || "PENDENT DE COMPLETAR A config.js") + "]"; el.classList.add("pendent-dada"); }
  });
  arrel.querySelectorAll("[data-web]").forEach(a => { a.href = CDV_CONFIG.organitzacio.web; a.textContent = CDV_CONFIG.organitzacio.web.replace(/^https?:\/\/(www\.)?/, ""); });
  const F = CDV_CONFIG.funcions || {};
  arrel.querySelectorAll("[data-funcio]").forEach(el => { el.hidden = !F[el.dataset.funcio]; });
  arrel.querySelectorAll("[data-mode]").forEach(el => { el.hidden = el.dataset.mode !== CDV_CONFIG.adapter; });
}


// --- Icones SVG ------------------------------------------------------------------------

const ICONES = {
  drop:     '<path d="M12 2.7c3.4 4.1 6.2 7.2 6.2 10.7a6.2 6.2 0 0 1-12.4 0c0-3.5 2.8-6.6 6.2-10.7Z"/>',
  trophy:   '<path d="M8 21h8M12 17v4M7 4h10v5a5 5 0 0 1-10 0V4Z"/><path d="M17 5h3v2a3 3 0 0 1-3 3M7 5H4v2a3 3 0 0 0 3 3"/>',
  calendar: '<rect x="3.5" y="5" width="17" height="15.5" rx="2"/><path d="M3.5 10h17M8 3v4M16 3v4"/>',
  map:      '<path d="M12 21s-6.5-5.6-6.5-10.5a6.5 6.5 0 0 1 13 0C18.5 15.4 12 21 12 21Z"/><circle cx="12" cy="10.5" r="2.3"/>',
  user:     '<circle cx="12" cy="8" r="3.6"/><path d="M4.5 20.5a7.5 7.5 0 0 1 15 0"/>',
  users:    '<circle cx="9" cy="8.5" r="3.2"/><path d="M2.8 20a6.2 6.2 0 0 1 12.4 0M16 5.6a3.2 3.2 0 0 1 0 5.8M18 14.2a6.2 6.2 0 0 1 3.2 5.8"/>',
  check:    '<path d="m5 12.5 4.5 4.5L19 7.5"/>',
  clock:    '<circle cx="12" cy="12" r="8.5"/><path d="M12 7.5V12l3 2"/>',
  shield:   '<path d="M12 3 5 6v5.5c0 4.4 2.9 7.6 7 9.5 4.1-1.9 7-5.1 7-9.5V6l-7-3Z"/><path d="m9 12 2.2 2.2L15.5 10"/>',
  chart:    '<path d="M4 20V4M4 20h16M8 16v-5M12.5 16V8M17 16v-8"/>',
  logout:   '<path d="M9 4.5H6A1.5 1.5 0 0 0 4.5 6v12A1.5 1.5 0 0 0 6 19.5h3M15 8l4 4-4 4M19 12H9.5"/>',
  menu:     '<path d="M4 7h16M4 12h16M4 17h16"/>',
  close:    '<path d="M6 6l12 12M18 6 6 18"/>',
  arrow:    '<path d="M5 12h14M13 6l6 6-6 6"/>',
  info:     '<circle cx="12" cy="12" r="8.5"/><path d="M12 11v5M12 8h.01"/>',
  alert:    '<path d="M12 3.5 2.8 19.5h18.4L12 3.5Z"/><path d="M12 10v4.5M12 17.2h.01"/>',
  flask:    '<path d="M9.5 3.5h5M10.5 3.5v6L5 19a1.5 1.5 0 0 0 1.3 2.2h11.4A1.5 1.5 0 0 0 19 19l-5.5-9.5v-6"/>',
  building: '<path d="M4 20.5h16M6 20.5V5.5a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v15M14 10h3a1 1 0 0 1 1 1v9.5M9 8.5h2M9 12h2M9 15.5h2"/>',
  heart:    '<path d="M12 20s-7.5-4.6-7.5-10A4.4 4.4 0 0 1 12 7.2 4.4 4.4 0 0 1 19.5 10c0 5.4-7.5 10-7.5 10Z"/>',
  bell:     '<path d="M6 17.5V11a6 6 0 0 1 12 0v6.5l1.5 1.5h-15L6 17.5ZM10 21h4"/>',
  eye:      '<path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12Z"/><circle cx="12" cy="12" r="2.8"/>',
  download: '<path d="M12 4v11M7.5 10.5 12 15l4.5-4.5M5 19.5h14"/>',
  search:   '<circle cx="11" cy="11" r="6.5"/><path d="m16 16 4.5 4.5"/>',
  settings: '<circle cx="12" cy="12" r="3"/><path d="M12 3v2.5M12 18.5V21M3 12h2.5M18.5 12H21M5.6 5.6l1.8 1.8M16.6 16.6l1.8 1.8M5.6 18.4l1.8-1.8M16.6 7.4l1.8-1.8"/>',
  trash:    '<path d="M4.5 7h15M9.5 7V4.5h5V7M6.5 7l.8 12.5h9.4L17.5 7M10 11v5M14 11v5"/>',
  refresh:  '<path d="M19.5 12a7.5 7.5 0 1 1-2.3-5.4M19.5 4.5v4h-4"/>',
  plus:     '<path d="M12 5v14M5 12h14"/>',
};

function icona(nom, mida = 20) {
  return `<svg class="icona" width="${mida}" height="${mida}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">${ICONES[nom] || ""}</svg>`;
}

function substituirIcones(arrel = document) {
  arrel.querySelectorAll("[data-icon]").forEach(el => {
    el.innerHTML = icona(el.dataset.icon, Number(el.dataset.mida) || 20);
    el.removeAttribute("data-icon");
  });
}


// --- Animacions ---------------------------------------------------------------------------

const MOVIMENT_REDUIT = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
document.documentElement.classList.add("js");

// Comptador animat: <span data-compta="165.5" data-dec="1">
function animarComptadors(arrel = document) {
  arrel.querySelectorAll("[data-compta]:not([data-fet])").forEach(el => {
    el.dataset.fet = "1";
    const final = parseFloat(el.dataset.compta);
    const dec = parseInt(el.dataset.dec || "0", 10);
    el.textContent = formatNum(final, dec);                       // valor final per defecte (accessibilitat)
    if (MOVIMENT_REDUIT || !("IntersectionObserver" in window)) return;
    const obs = new IntersectionObserver(entrades => {
      if (!entrades[0].isIntersecting) return;
      obs.disconnect();
      const durada = 1100, t0 = performance.now();
      el.textContent = formatNum(0, dec);
      (function pas(t) {
        const p = Math.min(1, (t - t0) / durada);
        el.textContent = formatNum(final * (1 - Math.pow(1 - p, 3)), dec);
        if (p < 1) requestAnimationFrame(pas); else el.textContent = formatNum(final, dec);
      })(t0);
    }, { threshold: 0.4 });
    obs.observe(el);
  });
}

// Revela: afegeix .en-vista quan l'element entra a la pantalla (una sola vegada)
function iniciarRevela(arrel = document) {
  const elements = arrel.querySelectorAll("[data-revela]:not(.en-vista)");
  if (MOVIMENT_REDUIT || !("IntersectionObserver" in window)) { elements.forEach(e => e.classList.add("en-vista")); return; }
  const obs = new IntersectionObserver(entrades => {
    entrades.forEach(e => { if (e.isIntersecting) { e.target.classList.add("en-vista"); obs.unobserve(e.target); } });
  }, { threshold: 0.35 });
  elements.forEach(e => obs.observe(e));
}


// --- Utilitats d'interfície -------------------------------------------------------------------

// Esquelet mentre carreguen dades
function esquelet(el, files = 4) {
  el.setAttribute("aria-busy", "true");
  el.innerHTML = `<div class="esquelet" aria-hidden="true">${"<i></i>".repeat(files)}</div><span class="nomes-lectors" role="status">Carregant…</span>`;
}

// Error amb opció de reintentar
function mostraError(el, err, reintenta) {
  el.removeAttribute("aria-busy");
  const missatge = (err && err.message) || "S'ha produït un error inesperat.";
  el.innerHTML = `<div class="alerta alerta--error" role="alert">${icona("alert")}<div><p><strong>No s'ha pogut carregar.</strong> ${esc(missatge)}</p>${reintenta ? `<p class="mt-4"><button type="button" class="btn btn--secundari btn--petit" data-reintenta>${icona("refresh", 16)}Torna-ho a provar</button></p>` : ""}</div></div>`;
  const b = el.querySelector("[data-reintenta]");
  if (b) b.addEventListener("click", reintenta);
}

// Gestió comuna d'errors d'API: si la sessió ha caducat, porta a l'accés
function gestionaError(err) {
  if (err && err.codi === "no-autenticat") { location.href = "acces.html?next=" + encodeURIComponent(location.pathname.split("/").pop() || "index.html"); return true; }
  return false;
}

// Diàleg de confirmació accessible (<dialog>); retorna una promesa amb true/false
function confirmaDialeg({ titol, text, boto = "Confirma", perill = false }) {
  return new Promise(resolt => {
    const d = document.createElement("dialog");
    d.className = "dialeg";
    d.setAttribute("aria-labelledby", "dialeg-titol");
    d.innerHTML = `<form method="dialog"><h2 id="dialeg-titol">${esc(titol)}</h2><p>${esc(text)}</p>
      <div class="accions mt-5"><button type="submit" value="no" class="btn btn--secundari">Cancel·la</button>
      <button type="submit" value="si" class="btn ${perill ? "btn--perill" : "btn--primari"}">${esc(boto)}</button></div></form>`;
    document.body.appendChild(d);
    d.addEventListener("close", () => { const si = d.returnValue === "si"; d.remove(); resolt(si); });
    d.showModal();
    d.querySelector('button[value="no"]').focus();
  });
}

function descarrega(nomFitxer, contingut, tipus = "text/plain") {
  const blob = contingut instanceof Blob ? contingut : new Blob([contingut], { type: tipus + ";charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = Object.assign(document.createElement("a"), { href: url, download: nomFitxer });
  document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function anunciar(missatge) {
  let r = document.getElementById("regio-estat");
  if (!r) {
    r = document.createElement("div");
    r.id = "regio-estat"; r.className = "nomes-lectors"; r.setAttribute("role", "status");
    document.body.appendChild(r);
  }
  r.textContent = "";
  setTimeout(() => { r.textContent = missatge; }, 50);
}

// Missatge breu no bloquejant (confirmacions)
function avisa(missatge) {
  let c = document.getElementById("avisos");
  if (!c) { c = document.createElement("div"); c.id = "avisos"; c.className = "avisos"; document.body.appendChild(c); }
  const el = document.createElement("div");
  el.className = "avis-breu"; el.setAttribute("role", "status");
  el.innerHTML = `${icona("check", 18)}<span>${esc(missatge)}</span>`;
  c.appendChild(el);
  setTimeout(() => { el.classList.add("surt"); setTimeout(() => el.remove(), 300); }, 4000);
}

// Pàgina només per a un tipus d'usuari. Si no coincideix, mostra #vista-acces i retorna false.
function requerirRol(tipus, missatgeSortida) {
  if (USUARI && USUARI.tipus === tipus) return true;
  const caixa = document.getElementById("vista-acces");
  if (caixa) {
    caixa.hidden = false;
    if (USUARI) {
      const p = caixa.querySelector("[data-missatge]");
      if (p && missatgeSortida) p.textContent = missatgeSortida;
      const botons = caixa.querySelector("[data-botons]");
      if (botons) botons.innerHTML = `<a class="btn btn--primari" href="index.html">Torna a l'inici</a>`;
    }
  }
  return false;
}


// Errors de formulari accessibles: missatge en línia (#<id>-err), aria-invalid i resum enllaçat amb focus.
// errors = [{ id: "camp-id", text: "..." }]. Retorna true si n'hi ha.
function mostraErrorsFormulari(form, resum, errors) {
  form.querySelectorAll("[aria-invalid]").forEach(i => i.removeAttribute("aria-invalid"));
  form.querySelectorAll(".error-camp").forEach(e => { e.hidden = true; e.textContent = ""; });
  if (!errors.length) { resum.hidden = true; return false; }
  errors.forEach(er => {
    const inp = document.getElementById(er.id), msg = document.getElementById(er.id + "-err");
    if (inp) {
      inp.setAttribute("aria-invalid", "true");
      const d = (inp.getAttribute("aria-describedby") || "").split(" ").filter(Boolean);
      if (!d.includes(er.id + "-err")) d.push(er.id + "-err");
      inp.setAttribute("aria-describedby", d.join(" "));
    }
    if (msg) { msg.textContent = er.text; msg.hidden = false; }
  });
  resum.innerHTML = `<h2>Revisa ${errors.length === 1 ? "aquest camp" : "aquests camps"}</h2><ul class="llista-simple">${errors.map(e => `<li><a href="#${e.id}">${esc(e.text)}</a></li>`).join("")}</ul>`;
  resum.hidden = false;
  resum.focus();
  resum.querySelectorAll("a").forEach(a => a.addEventListener("click", ev => { ev.preventDefault(); const t = document.getElementById(a.getAttribute("href").slice(1)); if (t) t.focus(); }));
  return true;
}

// Executa una acció asíncrona amb el botó desactivat i un text de progrés
async function ambCarrega(boto, text, accio) {
  const original = boto.innerHTML;
  boto.disabled = true; boto.setAttribute("aria-busy", "true"); boto.textContent = text;
  try { return await accio(); }
  finally { boto.disabled = false; boto.removeAttribute("aria-busy"); boto.innerHTML = original; }
}

// Ordre de les opcions d'un <select> amb universitats
function omplirUniversitats(select, universitats, marcador = "Selecciona la teva universitat") {
  select.innerHTML = `<option value="">${esc(marcador)}</option>` + universitats.map(u => `<option value="${u.id}">${esc(u.nom)}</option>`).join("");
}

// --- Capçalera ----------------------------------------------------------------------------------

function renderNav() {
  const cap = document.getElementById("main-nav");
  if (!cap) return;
  const pagina = window.location.pathname.split("/").pop() || "index.html";
  const adm = USUARI && USUARI.tipus === "admin";

  const enllacos = [
    { href: "index.html",         text: "Inici" },
    { href: "classificacio.html", text: "Classificació" },
    { href: "campanyes.html",     text: "Campanyes" },
    { href: "punts.html",         text: "On donar" },
  ];
  if (USUARI && USUARI.tipus === "estudiant") {
    enllacos.push({ href: "donacio.html", text: "Donar sang", propi: true });
    enllacos.push({ href: "perfil.html",  text: "El meu perfil", propi: true });
  }

  const actiu = h => (pagina === h ? ' aria-current="page"' : "");
  const llista = enllacos.map(l => `<li><a href="${l.href}" class="nav-link${l.propi ? " nav-link--propi" : ""}"${actiu(l.href)}>${l.text}</a></li>`).join("");

  let compte;
  if (USUARI) {
    const nomVisible = adm ? CDV_CONFIG.organitzacio.sigla : USUARI.nom;
    const destiCompte = adm ? "estadistiques.html" : (CDV_CONFIG.funcions.compteDonant ? "compte.html" : "perfil.html");
    compte = `<div class="nav-compte">
      <a class="nav-qui" href="${destiCompte}" aria-label="${adm ? "Gestió" : "El meu compte"}: ${esc(nomVisible)}"><span class="nav-qui-rol">${adm ? "Personal" : "Compte"}</span>${esc(nomVisible)}</a>
      <button type="button" class="btn btn--fantasma btn--petit" id="btn-sortir">${icona("logout", 16)}Sortir</button></div>`;
  } else {
    compte = `<div class="nav-compte"><a href="acces.html" class="btn btn--primari btn--petit">Entrar o registrar-se</a></div>`;
  }

  const gestio = adm ? `
    <nav class="gestio-barra" aria-label="Gestió">
      <div class="contenidor"><span class="gestio-titol">Gestió</span><ul>
        ${[["campanyes.html", "Campanyes", "calendar", true],
           ["estadistiques.html", "Estadístiques", "chart", true],
           ["usuaris.html", "Persones", "users", CDV_CONFIG.funcions.gestioPersones],
           ["universitats.html", "Universitats", "building", CDV_CONFIG.funcions.gestioUniversitats]]
          .filter(x => x[3]).map(([h, t, i]) => `<li><a href="${h}"${actiu(h)}>${icona(i, 16)}${t}</a></li>`).join("")}
      </ul></div>
    </nav>` : "";

  cap.innerHTML = `
    <a class="salta" href="#contingut">Salta al contingut</a>
    <div class="nav-inner">
      <a href="index.html" class="nav-marca">
        <span class="nav-gota">${icona("drop", 22)}</span>
        <span>${esc(CDV_CONFIG.app.nom)}</span>
      </a>
      <button type="button" class="nav-toggle" id="nav-toggle" aria-expanded="false" aria-controls="nav-panell" aria-label="Obre el menú">
        <span class="nav-toggle-obrir">${icona("menu", 24)}</span>
        <span class="nav-toggle-tancar">${icona("close", 24)}</span>
      </button>
      <div class="nav-panell" id="nav-panell">
        <nav aria-label="Principal"><ul class="nav-llista">${llista}</ul></nav>
        ${compte}
      </div>
    </div>${gestio}`;

  const toggle = document.getElementById("nav-toggle");
  toggle.addEventListener("click", () => {
    const obert = cap.classList.toggle("obert");
    toggle.setAttribute("aria-expanded", String(obert));
    toggle.setAttribute("aria-label", obert ? "Tanca el menú" : "Obre el menú");
  });
  document.addEventListener("keydown", e => {
    if (e.key === "Escape" && cap.classList.contains("obert")) { toggle.click(); toggle.focus(); }
  });

  const sortir = document.getElementById("btn-sortir");
  if (sortir) sortir.addEventListener("click", async () => { await API.sortir(); location.href = "index.html"; });
}


// --- Peu de pàgina ---------------------------------------------------------------------------------

function renderPeu() {
  const peu = document.getElementById("peu");
  if (!peu) return;
  const org = CDV_CONFIG.organitzacio;
  const reinicia = CDV_CONFIG.adapter === "local" && CDV_CONFIG.demo.permetReiniciar;
  peu.innerHTML = `
    <div class="peu-inner">
      <div>
        <p class="peu-marca">${icona("drop", 20)} ${esc(CDV_CONFIG.app.nom)}</p>
        <p class="peu-text">Competició solidària de donació de sang entre universitats. Una iniciativa de ${esc(org.nom)}.</p>
      </div>
      <nav aria-label="Peu de pàgina">
        <ul class="peu-llista">
          <li><a href="${esc(org.web)}" rel="noopener" target="_blank">${esc(org.web.replace(/^https?:\/\/(www\.)?/, ""))}</a></li>
          <li><a href="personal.html">Accés del personal</a></li>
        </ul>
      </nav>
      <p class="peu-petit">© <span id="any-peu"></span> ${esc(org.nom)}.${reinicia ? ' <button type="button" class="enllac-boto" id="btn-reiniciar">Reinicia les dades de demostració</button>' : ""}</p>
    </div>`;
  document.getElementById("any-peu").textContent = new Date().getFullYear();
  const b = document.getElementById("btn-reiniciar");
  if (b) b.addEventListener("click", async () => {
    if (await confirmaDialeg({ titol: "Reiniciar la demostració", text: "Es tornaran a carregar les dades de demostració i es tancarà la sessió.", boto: "Reinicia", perill: true })) {
      API.reiniciar(); location.href = "index.html";
    }
  });
}


// --- Arrencada ------------------------------------------------------------------------------------------

document.addEventListener("DOMContentLoaded", async () => {
  await triaAdaptador();
  try {
    if (CDV_CONFIG.adapter === "local") inicialitzarDades();
    USUARI = await API.sessio();
  } catch (e) { USUARI = null; }
  // Guanyadores de cursos anteriors: al servidor surten de la base de dades
  try { const g = await API.guanyadores(); if (g !== GUANYADORES_ANTERIORS) GUANYADORES_ANTERIORS.splice(0, Infinity, ...g); } catch (e) { /* es mantenen les conegudes */ }
  renderNav();
  renderPeu();
  const bloquejada = bloquejaPaginaSiDesactivada();
  substituirIcones();
  aplicaConfig();
  if (bloquejada) return;
  document.dispatchEvent(new Event("cdv:llest"));
  animarComptadors();
  iniciarRevela();
});
