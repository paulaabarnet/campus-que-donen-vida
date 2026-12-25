// ===================================================
// CAMPUS QUE DONEN VIDA — js/totp.js
// TOTP (RFC 6238) per al mode local: HMAC-SHA1, 6 dígits, finestres de 5 minuts.
// Ha de donar el mateix codi que TotpService.java del servidor.
//
// ATENCIÓ: els secrets d'aquí són de DEMOSTRACIÓ i públics. Els codis reals els
// genera un dispositiu extern al punt de donació; el servidor mai serveix el secret.
// ===================================================

const TOTP_PAS_MS = 300000;

const SECRETS_DEMO = {
  1: "demo-secret-punt-1-not-for-production",
  2: "demo-secret-punt-2-not-for-production",
  3: "demo-secret-punt-3-not-for-production",
  4: "demo-secret-punt-4-not-for-production",
  5: "demo-secret-punt-5-not-for-production",
};

async function totpCodi(secret, instantMs = Date.now()) {
  const comptador = BigInt(Math.floor(instantMs / TOTP_PAS_MS));
  const bytes = new Uint8Array(8);
  new DataView(bytes.buffer).setBigUint64(0, comptador, false);
  const clau = await crypto.subtle.importKey("raw", new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-1" }, false, ["sign"]);
  const h = new Uint8Array(await crypto.subtle.sign("HMAC", clau, bytes));
  const o = h[h.length - 1] & 0x0f;
  const n = ((h[o] & 0x7f) << 24) | (h[o + 1] << 16) | (h[o + 2] << 8) | h[o + 3];
  return String(n % 1000000).padStart(6, "0");
}

// [codi actual, codi de la finestra anterior] (el servidor accepta tots dos)
async function totpCodisValids(secret, instantMs = Date.now()) {
  return [await totpCodi(secret, instantMs), await totpCodi(secret, instantMs - TOTP_PAS_MS)];
}

function totpSegonsRestants(instantMs = Date.now()) {
  return Math.ceil((TOTP_PAS_MS - (instantMs % TOTP_PAS_MS)) / 1000);
}
