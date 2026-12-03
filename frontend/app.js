"use strict";
const LS = {
  get(k, d) { try { return sessionStorage.getItem(k) ?? d; } catch (e) { return d; } },
  set(k, v) { try { v == null ? sessionStorage.removeItem(k) : sessionStorage.setItem(k, v); } catch (e) {} }
};
const S = { api: LS.get("api", "http://localhost:8080"), demo: LS.get("demo", "0") === "1", token: LS.get("token", ""), user: JSON.parse(LS.get("user", "null")) };
const $ = s => document.querySelector(s);
const esc = s => String(s ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const isAdmin = () => S.user && S.user.role === "ADMIN";
const fmtDate = d => d ? new Date(d).toLocaleString("pt-BR") : "—";
const pct = p => (p * 100).toFixed(1).replace(".", ",") + "%";

const OPT = {
  tipo_envolvido: ["Condutor", "Passageiro", "Pedestre", "Cavaleiro"],
  tipo_veiculo: ["Automóvel", "Bicicleta", "Caminhonete", "Caminhão", "Caminhão-trator", "Camioneta", "Micro-ônibus", "Motocicleta", "Motoneta", "Utilitário", "Ônibus", "Sem veículo", "Outros"],
  tipo_acidente: ["Atropelamento de Animal", "Atropelamento de Pedestre", "Capotamento", "Colisão com objeto", "Colisão frontal", "Colisão lateral mesmo sentido", "Colisão lateral sentido oposto", "Colisão transversal", "Colisão traseira", "Engavetamento", "Eventos atípicos", "Incêndio", "Queda de ocupante de veículo", "Saída de leito carroçável", "Tombamento", "Outros"],
  br: ["BR-135", "BR-20", "BR-222", "BR-230", "BR-235", "BR-316", "BR-343", "BR-402", "BR-407", "Outros"],
  dia_semana: ["segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado", "domingo"],
  fase_dia: ["Amanhecer", "Pleno dia", "Anoitecer", "Plena Noite"],
  condicao_metereologica: ["Céu Claro", "Sol", "Nublado", "Chuva", "Garoa/Chuvisco", "Nevoeiro/Neblina", "Outros"],
  tipo_pista: ["Simples", "Dupla", "Múltipla"],
  uso_solo: ["Sim", "Não"],
  faixa_etaria: ["0-17", "18-29", "30-44", "45-59", "60+"]
};
const LBL = { tipo_envolvido: "Tipo de envolvido", tipo_veiculo: "Tipo de veículo", tipo_acidente: "Tipo de sinistro", br: "Rodovia", dia_semana: "Dia da semana", fase_dia: "Fase do dia", condicao_metereologica: "Condição meteorológica", tipo_pista: "Tipo de pista", uso_solo: "Uso do solo (área urbana)", faixa_etaria: "Faixa etária" };
const OPCIONAL = ["tipo_veiculo", "condicao_metereologica", "faixa_etaria"];
const TRACADO = { aclive: "Subida", curva: "Curva", declive: "Descida", em_obras: "Em obras", intersecao_de_vias: "Interseção de vias", ponte: "Ponte", reta: "Reta", retorno_regulamentado: "Retorno regulamentado", rotatoria: "Rotatória", viaduto: "Viaduto", outros: "Outros" };

// Horas aceitas em cada fase do dia. As mesmas regras estão no AccidentRequest.java.
const HORAS_FASE = { "Amanhecer": h => h >= 3 && h <= 7, "Pleno dia": h => h >= 5 && h <= 18, "Anoitecer": h => h >= 16 && h <= 19, "Plena Noite": h => h >= 17 || h <= 5 };
const DICA_FASE = { "Amanhecer": "das 3h às 7h", "Pleno dia": "das 5h às 18h", "Anoitecer": "das 16h às 19h", "Plena Noite": "das 17h às 5h" };
function incoerencias(b) {
  const bad = [], semVeiculo = b.tipo_veiculo === "Sem veículo", aPe = ["Pedestre", "Cavaleiro"].includes(b.tipo_envolvido);
  if (Number.isInteger(b.hora) && b.hora >= 0 && b.hora <= 23 && HORAS_FASE[b.fase_dia] && !HORAS_FASE[b.fase_dia](b.hora)) bad.push({ field: LBL.fase_dia, message: `"${b.fase_dia}" não combina com ${b.hora}h (use ${DICA_FASE[b.fase_dia]}).` });
  if (b.tipo_envolvido && b.tipo_veiculo && aPe !== semVeiculo) bad.push({ field: LBL.tipo_veiculo, message: aPe ? `${b.tipo_envolvido} deve usar "Sem veículo".` : `${b.tipo_envolvido} precisa estar em um veículo.` });
  if ((aPe || semVeiculo) && b.idade_veiculo != null) bad.push({ field: "Idade do veículo", message: "deixe em branco para quem está sem veículo." });
  if (b.fase_dia === "Plena Noite" && b.condicao_metereologica === "Sol") bad.push({ field: LBL.condicao_metereologica, message: '"Sol" não combina com Plena Noite (use "Céu Claro").' });
  if (!Object.keys(TRACADO).some(k => b["tracado_" + k])) bad.push({ field: "Traçado da via", message: "marque ao menos uma opção." });
  if (b.tracado_reta && b.tracado_curva) bad.push({ field: "Traçado da via", message: "escolha Reta ou Curva, não as duas." });
  if (b.tracado_aclive && b.tracado_declive) bad.push({ field: "Traçado da via", message: "escolha Subida ou Descida, não as duas." });
  return bad;
}

class ApiError extends Error { constructor(m, status, errors) { super(m); this.status = status; this.errors = errors || []; } }
const DB = { users: [{ id: 1, name: "Gestora Demo", email: "gestor@demo.com", role: "ADMIN", active: true, createdAt: new Date().toISOString() }, { id: 2, name: "Operador Demo", email: "operador@demo.com", role: "USER", active: true, createdAt: new Date().toISOString() }], preds: [], seq: 1 };
function mockPredict(body, uid) {
  let p = 0.04 + (body.hora >= 18 || body.hora <= 5 ? 0.07 : 0) + (["Motocicleta", "Motoneta", "Bicicleta"].includes(body.tipo_veiculo) ? 0.12 : 0) + (["Pedestre", "Cavaleiro"].includes(body.tipo_envolvido) ? 0.15 : 0) + (/frontal|Capot|Atropelamento de Pedestre/.test(body.tipo_acidente) ? 0.1 : 0) + (body.tracado_curva ? 0.03 : 0);
  p = Math.min(p, 0.95);
  const f = (feature, c) => ({ feature, contribution: c, direction: c > 0 ? "aumenta" : "reduz" });
  const top = [f("cat__tipo_veiculo_" + (body.tipo_veiculo || "Outros"), p > .1 ? 0.12 : -0.04), f("cat__tipo_acidente_" + body.tipo_acidente, p > .12 ? 0.09 : -0.02), f("num__hora", body.hora >= 18 || body.hora <= 5 ? 0.06 : -0.03), f("cat__tipo_envolvido_" + body.tipo_envolvido, -0.02), f("num__trecho_km", 0.01)];
  const risk = p < 0.0615 ? "baixo" : p < 0.1224 ? "medio" : "alto";
  return { id: DB.seq++, userId: uid, request: body, createdAt: new Date().toISOString(), analysisId: null, reviewRequestedAt: null, result: { model_version: "1.0.0 (demo)", model_name: "svc", probability: p, predicted_class: p >= 0.1224 ? 1 : 0, predicted_label: p >= 0.1224 ? "grave_ou_obito" : "ileso_ou_leve", risk, medium_threshold: 0.0615, high_threshold: 0.1224, explanation: { method: "PermutationSHAP", base_value: 0.2, top_factors: top } } };
}
async function mock(method, path, body) {
  await new Promise(r => setTimeout(r, 250));
  const u = S.user, url = new URL(path, "http://x"), q = url.searchParams, p = url.pathname;
  if (p === "/api/auth/login" || p === "/api/auth/register") {
    let usr = DB.users.find(x => x.email === (body.email || "").toLowerCase());
    if (p.endsWith("register")) { if (usr) throw new ApiError("E-mail já cadastrado.", 409); usr = { id: DB.users.length + 1, name: body.name, email: body.email.toLowerCase(), role: "USER", active: true, createdAt: new Date().toISOString() }; DB.users.push(usr); }
    else if (!usr) throw new ApiError("Credenciais inválidas.", 401);
    return { token: "demo", type: "Bearer", user: usr };
  }
  if (p === "/api/predict") { const r = mockPredict(body, u.id); DB.preds.unshift(r); return r.result; }
  if (p === "/api/predictions") {
    let l = DB.preds.filter(x => isAdmin() || x.userId === u.id);
    if (q.get("userId")) l = l.filter(x => x.userId == q.get("userId"));
    if (q.get("risk")) l = l.filter(x => x.result.risk === q.get("risk"));
    if (q.get("from")) l = l.filter(x => x.createdAt >= q.get("from"));
    if (q.get("to")) l = l.filter(x => x.createdAt < q.get("to"));
    return l;
  }
  let m = p.match(/^\/api\/predictions\/(\d+)(\/review)?$/);
  if (m) { const x = DB.preds.find(z => z.id == m[1]); if (!x) throw new ApiError("Predição não encontrada.", 404); if (m[2]) x.reviewRequestedAt = new Date().toISOString(); return x; }
  if (p === "/api/users" && method === "GET") return DB.users;
  m = p.match(/^\/api\/users\/(\d+)$/);
  if (m) { const x = DB.users.find(z => z.id == m[1]); if (method === "PUT") { x.name = body.name; if (body.role) x.role = body.role; } if (method === "DELETE") { x.active = false; return null; } return x; }
  if (p === "/api/model") return { versao_modelo: "1.0.0 (demo)", modelo_vencedor: "svc", dados: { registros: 14193, periodo: ["2022-01-01", "2026-10-31"] }, metricas_teste: { registros_teste: 2838, f2_classe_1: 0.703, recall_classe_1: 0.854, precisao_classe_1: 0.412, roc_auc: 0.818 }, configuracao_operacional: { limiar_medio: 0.0615, limiar_alto: 0.1224 } };
  if (p === "/api/model-card") return "# Model Card (demonstração)\n\nNo modo demonstração o texto real do model card não é carregado.\n\n- Conecte ao back-end para ver o documento oficial.";
  throw new ApiError("Rota não simulada: " + p, 404);
}
async function api(method, path, body) {
  if (S.demo) return mock(method, path, body);
  let res;
  try {
    res = await fetch(S.api.replace(/\/$/, "") + path, { method, headers: { ...(body ? { "Content-Type": "application/json" } : {}), ...(S.token ? { Authorization: "Bearer " + S.token } : {}) }, body: body ? JSON.stringify(body) : undefined });
  } catch (e) { throw new ApiError("Não foi possível conectar ao servidor em " + S.api + ". Confira se o back-end está no ar e se esta origem está em CORS_ALLOWED_ORIGINS.", 0); }
  if (res.status === 204) return null;
  const ct = res.headers.get("content-type") || "";
  const data = ct.includes("json") ? await res.json().catch(() => null) : await res.text();
  if (!res.ok) {
    if (res.status === 401 && S.token) { logout(); throw new ApiError("Sessão expirada. Entre novamente.", 401); }
    const msg = res.status === 403 ? "Você não tem permissão para esta ação." : (data && data.detail) || "Erro " + res.status;
    throw new ApiError(msg, res.status, data && data.errors);
  }
  return data;
}

function saveSession(r) { S.token = r.token; S.user = r.user; LS.set("token", r.token); LS.set("user", JSON.stringify(r.user)); }
function logout() { S.token = ""; S.user = null; LS.set("token", null); LS.set("user", null); location.hash = "#/login"; }
const showErr = e => `<div class="err" role="alert">${esc(e.message)}${e.errors && e.errors.length ? "<ul>" + e.errors.map(x => `<li><b>${esc(x.field)}</b>: ${esc(x.message)}</li>`).join("") + "</ul>" : ""}</div>`;
const ROUTES = { login: viewLogin, predict: viewPredict, result: viewResult, history: viewHistory, model: viewModel, privacy: viewPrivacy, users: viewUsers };
function header() {
  const r = (location.hash.slice(2) || "").split("/")[0];
  const link = (k, t) => `<a href="#/${k}" class="${r === k || (k === "predict" && r === "result") ? "on" : ""}">${t}</a>`;
  $("#hd").innerHTML = `<div class="bar"><a class="brand" href="#/predict">Triagem de gravidade<small>Apoio ao despacho · sinistros PRF no Piauí${S.demo ? " · MODO DEMONSTRAÇÃO" : ""}</small></a>` +
    (S.user ? `<nav aria-label="Principal">${link("predict", "Nova predição")}${link("history", isAdmin() ? "Auditoria" : "Meu histórico")}${isAdmin() ? link("users", "Usuários") : ""}${link("model", "Transparência")}${link("privacy", "Privacidade")}</nav><span class="who">${esc(S.user.name)} (${isAdmin() ? "gestor" : "operador"}) <button class="btn sec" style="padding:4px 10px;color:#fff;border-color:#ffffff55" id="out">Sair</button></span>` : `<nav>${link("privacy", "Privacidade")}</nav>`) + `</div>`;
  const o = $("#out"); if (o) o.onclick = logout;
}
async function route() {
  const [r, arg] = (location.hash.slice(2) || "predict").split("/");
  if (!S.user && !["login", "privacy"].includes(r)) { location.hash = "#/login"; return; }
  if (S.user && r === "login") { location.hash = "#/predict"; return; }
  if (r === "users" && !isAdmin()) { location.hash = "#/predict"; return; }
  header();
  const app = $("#app"); app.innerHTML = '<p class="mut">Carregando…</p>';
  try { await (ROUTES[r] || viewPredict)(app, arg); } catch (e) { app.innerHTML = showErr(e); }
  window.scrollTo(0, 0);
}
addEventListener("hashchange", route);

function viewLogin(app) {
  let mode = "login";
  const draw = (err) => {
    app.innerHTML = `<div class="login card"><h1>Entrar</h1><p class="sub">Sistema de apoio à decisão. A palavra final é sempre da equipe.</p>
    <div class="tabs"><button class="btn ${mode === "login" ? "" : "sec"}" data-m="login">Entrar</button><button class="btn ${mode === "reg" ? "" : "sec"}" data-m="reg">Criar conta</button></div>
    <form id="f">${mode === "reg" ? '<label>Nome<input name="name" required maxlength="120" autocomplete="name"></label><div class="sp"></div>' : ""}
    <label>E-mail<input name="email" type="email" required maxlength="254" autocomplete="username"></label><div class="sp"></div>
    <label>Senha ${mode === "reg" ? '<span class="h">(mínimo 8 caracteres)</span>' : ""}<input name="password" type="password" required minlength="${mode === "reg" ? 8 : 1}" maxlength="72" autocomplete="${mode === "reg" ? "new-password" : "current-password"}"></label>
    ${err ? showErr(err) : ""}<div class="sp"></div><button class="btn" style="width:100%">${mode === "reg" ? "Criar conta" : "Entrar"}</button></form>
    <details><summary>Servidor e modo demonstração</summary><div class="sp"></div>
    <label>URL do back-end<input id="api" value="${esc(S.api)}"></label><div class="sp"></div>
    <label class="chk"><input type="checkbox" id="demo" ${S.demo ? "checked" : ""}>Modo demonstração (dados simulados no navegador; use gestor@demo.com ou operador@demo.com, qualquer senha)</label></details></div>`;
    app.querySelectorAll("[data-m]").forEach(b => b.onclick = () => { mode = b.dataset.m; draw(); });
    $("#api").onchange = e => { S.api = e.target.value.trim(); LS.set("api", S.api); };
    $("#demo").onchange = e => { S.demo = e.target.checked; LS.set("demo", S.demo ? "1" : "0"); header(); };
    $("#f").onsubmit = async ev => {
      ev.preventDefault(); const d = Object.fromEntries(new FormData(ev.target)); d.email = d.email.trim().toLowerCase();
      const btn = ev.target.querySelector(".btn"); btn.disabled = true;
      try { saveSession(await api("POST", "/api/auth/" + (mode === "reg" ? "register" : "login"), d)); location.hash = "#/predict"; } catch (e) { draw(e); }
    };
  };
  draw();
}

function viewPredict(app) {
  const sel = k => `<label>${LBL[k]}${OPCIONAL.includes(k) ? ' <span class="h">(opcional)</span>' : ""}<select name="${k}" ${OPCIONAL.includes(k) ? "" : "required"}><option value="">${OPCIONAL.includes(k) ? "Não informado" : "Selecione"}</option>${OPT[k].map(o => `<option>${esc(o)}</option>`).join("")}</select></label>`;
  app.innerHTML = `<h1>Nova predição</h1><p class="sub">Descreva a pessoa envolvida e o local do sinistro. O sistema estima o risco de ferimento grave ou óbito.</p>
  <form id="f" class="card" novalidate><h2>Pessoa e veículo</h2><div class="grid">${["tipo_envolvido", "faixa_etaria", "tipo_veiculo"].map(sel).join("")}
  <label>Idade do veículo (anos) <span class="h">(opcional)</span><input name="idade_veiculo" type="number" min="0" max="76" step="1"></label></div>
  <fieldset><legend>Sinistro</legend><div class="grid">${["tipo_acidente", "br"].map(sel).join("")}<label>Quilômetro <span class="h">(usamos só o trecho de 10 km)</span><input name="trecho_km" type="number" min="0" max="659.9" step="0.1" required></label>${["dia_semana"].map(sel).join("")}
  <label>Hora (0 a 23)<input name="hora" type="number" min="0" max="23" step="1" required></label>${["fase_dia", "condicao_metereologica", "tipo_pista", "uso_solo"].map(sel).join("")}</div></fieldset>
  <fieldset><legend>Traçado da via (marque ao menos um)</legend><div class="grid">${Object.entries(TRACADO).map(([k, t]) => `<label class="chk"><input type="checkbox" name="tracado_${k}">${t}</label>`).join("")}</div></fieldset>
  <div id="msg"></div><div class="sp"></div><button class="btn">Estimar risco</button></form>`;
  $("#f").onsubmit = async ev => {
    ev.preventDefault(); const f = ev.target, body = {}, bad = [];
    for (const k of Object.keys(OPT)) { const v = f[k].value; if (v) body[k] = v; else if (!OPCIONAL.includes(k)) bad.push({ field: LBL[k], message: "selecione uma opção." }); }
    for (const k of ["hora", "trecho_km"]) { const v = f[k].value; if (v === "") bad.push({ field: k === "hora" ? "Hora" : "Quilômetro", message: "campo obrigatório." }); else body[k] = Number(v); }
    if (body.hora != null && (body.hora < 0 || body.hora > 23 || !Number.isInteger(body.hora))) bad.push({ field: "Hora", message: "use um número inteiro de 0 a 23." });
    if (body.trecho_km != null && body.trecho_km < 0) bad.push({ field: "Quilômetro", message: "não pode ser negativo." });
    if (body.trecho_km >= 660) bad.push({ field: "Quilômetro", message: "o máximo é 659,9." });
    if (body.trecho_km != null) body.trecho_km = Math.floor(body.trecho_km / 10) * 10;
    if (f.idade_veiculo.value !== "") { body.idade_veiculo = Number(f.idade_veiculo.value); if (body.idade_veiculo < 0) bad.push({ field: "Idade do veículo", message: "não pode ser negativa." }); if (body.idade_veiculo > 76) bad.push({ field: "Idade do veículo", message: "o máximo é 76 anos." }); }
    for (const k of Object.keys(TRACADO)) body["tracado_" + k] = f["tracado_" + k].checked ? 1 : 0;
    bad.push(...incoerencias(body));
    if (bad.length) { $("#msg").innerHTML = showErr({ message: "Corrija os campos abaixo.", errors: bad }); return; }
    const btn = f.querySelector(".btn"); btn.disabled = true; btn.textContent = "Calculando…";
    try {
      const r = await api("POST", "/api/predict", body);
      let id = r.id;
      if (id == null) {
        const l = await api("GET", "/api/predictions");
        const mine = l.filter(x => x.userId === S.user.id);
        if (!mine.length) throw new ApiError("A predição foi feita, mas não foi possível localizá-la no histórico.", 0);
        id = Math.max(...mine.map(x => x.id));
      }
      location.hash = "#/result/" + id;
    }
    catch (e) { $("#msg").innerHTML = showErr(e); btn.disabled = false; btn.textContent = "Estimar risco"; }
  };
}

const RISK = { baixo: ["Risco baixo", "Probabilidade abaixo do limiar de atenção. Siga o fluxo normal de atendimento."], medio: ["Risco médio", "Probabilidade acima do limiar de atenção. Vale reforçar a checagem de vítimas."], alto: ["Risco alto", "Probabilidade acima do limiar de alerta. Priorize o despacho e o resgate."] };
function factorName(f) {
  const s = f.replace(/^(num|cat|bin|remainder)__/, "");
  const m = s.match(/^(tipo_\w+?|br|dia_semana|fase_dia|condicao_metereologica|uso_solo|faixa_etaria)_(.+)$/);
  if (m && LBL[m[1]] && OPT[m[1]]) return LBL[m[1]] + ": " + m[2];
  if (s.startsWith("tracado_")) return "Traçado: " + (TRACADO[s.slice(8)] || s.slice(8)).toLowerCase();
  return ({ hora: "Hora do dia", trecho_km: "Quilômetro do trecho", idade_veiculo: "Idade do veículo" })[s] || s.replace(/_/g, " ");
}
function factorText(f, req) {
  const v = req[f];
  if (OPT[f]) return LBL[f] + ": " + (v ?? "não informado");
  if (f.startsWith("tracado_")) return factorName(f) + (v ? " (sim)" : " (não)");
  if (f === "hora") return `Hora do dia: ${v}h`;
  if (f === "trecho_km") return `Trecho: km ${v} a ${v + 9}`;
  if (f === "idade_veiculo") return "Idade do veículo: " + (v == null ? "não informada" : v + " anos");
  return factorName(f);
}
async function viewResult(app, id) {
  const p = await api("GET", "/api/predictions/" + id), r = p.result, e = r.explanation || { top_factors: [] };
  const max = Math.max(...e.top_factors.map(x => Math.abs(x.contribution)), 0.0001), top = Math.max(r.high_threshold * 2, r.probability * 1.15, 0.25);
  const pos = v => Math.min(v / top, 1) * 100;
  const rv = RISK[r.risk] || [r.risk, ""];
  app.innerHTML = `<h1>Resultado da análise</h1><p class="sub">Predição nº ${p.id} · ${fmtDate(p.createdAt)} · modelo ${esc(r.model_version)}</p>
  <div class="card"><div class="row"><span class="tag t-${esc(r.risk)} big">${rv[0]}</span><span class="big">${pct(r.probability)}</span><span class="mut">de chance estimada de ferimento grave ou óbito</span></div><p>${rv[1]}</p>
  <div class="road" role="img" aria-label="Posição da probabilidade entre as faixas de risco"><i></i><div class="z z1" style="width:${pos(r.medium_threshold)}%"></div><div class="z z2" style="left:${pos(r.medium_threshold)}%;width:${pos(r.high_threshold) - pos(r.medium_threshold)}%"></div><div class="z z3" style="left:${pos(r.high_threshold)}%;right:0"></div>
  <div class="pin" style="left:${pos(r.probability)}%">${pct(r.probability)}</div><span class="lim" style="left:${pos(r.medium_threshold)}%">médio ${pct(r.medium_threshold)}</span><span class="lim" style="left:${pos(r.high_threshold)}%;top:62px">alto ${pct(r.high_threshold)}</span></div></div>
  <div class="card"><h2>O que mais pesou nesta estimativa</h2>${e.top_factors.length ? e.top_factors.map(x => `<div class="fac ${x.direction === "aumenta" ? "up" : "dn"}"><span>${esc(factorText(x.feature, p.request))}</span><div class="fb"><b style="${x.direction === "aumenta" ? "left:50%" : "right:50%"};width:${Math.abs(x.contribution) / max * 50}%"></b></div><span class="mut">${x.direction === "aumenta" ? "aumenta o risco" : "reduz o risco"}</span></div>`).join("") : '<p class="mut">Sem explicação disponível.</p>'}<p class="mut" style="font-size:13px">Método: ${esc(e.method || "—")}. Os fatores mostram associações do modelo com os dados históricos, não causas.</p></div>
  <div class="warn"><b>Apoio à decisão.</b> Esta é uma estimativa estatística feita com dados do Piauí. Ela não substitui o julgamento da equipe nem o protocolo de atendimento. Se discordar do resultado, peça revisão humana.</div><div class="sp"></div>
  <div class="row" id="act"><button class="btn" id="rev" ${p.reviewRequestedAt ? "disabled" : ""}>${p.reviewRequestedAt ? "Revisão solicitada" : "Solicitar revisão humana"}</button><a class="btn sec" href="#/predict">Nova predição</a><a class="btn sec" href="#/history">Ver histórico</a></div><div id="msg"></div>
  <details><summary>Dados informados</summary><div class="grid" style="margin-top:8px">${Object.entries(p.request).map(([k, v]) => `<div><span class="mut">${esc(LBL[k] || factorName(k))}</span><br>${esc(v)}</div>`).join("")}</div></details>`;
  if (p.reviewRequestedAt) $("#msg").innerHTML = `<div class="ok">Pedido registrado em ${fmtDate(p.reviewRequestedAt)}. O gestor verá a marcação na auditoria.</div>`;
  $("#rev").onclick = async ev => { ev.target.disabled = true; try { const n = await api("POST", `/api/predictions/${id}/review`); ev.target.textContent = "Revisão solicitada"; $("#msg").innerHTML = `<div class="ok">Pedido registrado em ${fmtDate(n.reviewRequestedAt)}.</div>`; } catch (er) { ev.target.disabled = false; $("#msg").innerHTML = showErr(er); } };
}

async function viewHistory(app) {
  const adm = isAdmin(); let users = [];
  if (adm) try { users = await api("GET", "/api/users"); } catch (e) {}
  app.innerHTML = `<h1>${adm ? "Auditoria" : "Meu histórico"}</h1><p class="sub">${adm ? "Todas as predições registradas, com filtros e pedidos de revisão." : "Predições feitas por você."}</p>
  <form class="card" id="flt"><div class="grid">${adm ? `<label>Usuário<select name="userId"><option value="">Todos</option>${users.map(u => `<option value="${u.id}">${esc(u.name)}</option>`).join("")}</select></label>` : ""}
  <label>Faixa de risco<select name="risk"><option value="">Todas</option><option value="baixo">Baixo</option><option value="medio">Médio</option><option value="alto">Alto</option></select></label>
  <label>De<input type="date" name="from"></label><label>Até (inclusive)<input type="date" name="to"></label></div><div class="sp"></div><button class="btn">Filtrar</button> <button class="btn sec" type="reset">Limpar</button></form><div id="list"></div>`;
  const load = async () => {
    const f = $("#flt"), q = new URLSearchParams();
    if (f.userId && f.userId.value) q.set("userId", f.userId.value);
    if (f.risk.value) q.set("risk", f.risk.value);
    if (f.from.value) q.set("from", new Date(f.from.value + "T00:00:00").toISOString());
    if (f.to.value) { const d = new Date(f.to.value + "T00:00:00"); d.setDate(d.getDate() + 1); q.set("to", d.toISOString()); }
    $("#list").innerHTML = '<p class="mut">Carregando…</p>';
    try {
      const l = await api("GET", "/api/predictions" + (q.toString() ? "?" + q : ""));
      const names = Object.fromEntries(users.map(u => [u.id, u.name]));
      const rev = l.filter(x => x.reviewRequestedAt).length;
      $("#list").innerHTML = l.length ? `<p class="mut">${l.length} predição(ões)${adm ? ` · ${rev} com revisão solicitada` : ""}</p><div class="card scroll"><table><thead><tr><th>Nº</th><th>Data</th>${adm ? "<th>Usuário</th>" : ""}<th>Faixa</th><th>Probabilidade</th><th>Sinistro</th><th>Revisão</th><th></th></tr></thead><tbody>${l.map(x => `<tr><td>${x.id}</td><td>${fmtDate(x.createdAt)}</td>${adm ? `<td>${esc(names[x.userId] || "#" + x.userId)}</td>` : ""}<td><span class="tag t-${esc(x.result.risk)}">${esc(x.result.risk)}</span></td><td>${pct(x.result.probability)}</td><td>${esc(x.request.tipo_acidente)} · ${esc(x.request.br)}</td><td>${x.reviewRequestedAt ? `<b style="color:var(--mid)">Solicitada</b> ${fmtDate(x.reviewRequestedAt)}` : '<span class="mut">—</span>'}</td><td><a href="#/result/${x.id}">Abrir</a></td></tr>`).join("")}</tbody></table></div>` : '<div class="card"><p>Nenhuma predição encontrada para estes filtros. <a href="#/predict">Fazer uma nova predição</a>.</p></div>';
    } catch (e) { $("#list").innerHTML = showErr(e); }
  };
  $("#flt").onsubmit = ev => { ev.preventDefault(); load(); };
  $("#flt").onreset = () => setTimeout(load);
  load();
}

function md(t) {
  t = t.replace(/^---[\s\S]*?---\s*/, ""); let out = "", ul = false;
  for (const raw of t.split(/\r?\n/)) {
    let l = esc(raw).replace(/`([^`]+)`/g, "<code>$1</code>").replace(/\*\*([^*]+)\*\*/g, "<b>$1</b>");
    const li = l.match(/^\s*[-*] (.*)/), h = l.match(/^(#{1,4}) (.*)/);
    if (li) { if (!ul) { out += "<ul>"; ul = true; } out += "<li>" + li[1] + "</li>"; continue; }
    if (ul) { out += "</ul>"; ul = false; }
    if (h) out += `<h${h[1].length + 1}>${h[2]}</h${h[1].length + 1}>`; else if (l.trim() && !/^\|?[-| :]+\|?$/.test(l)) out += l.startsWith("|") ? `<p class="mut">${l}</p>` : `<p>${l}</p>`;
  }
  return out + (ul ? "</ul>" : "");
}
async function viewModel(app) {
  const [m, card] = await Promise.all([api("GET", "/api/model"), api("GET", "/api/model-card")]);
  const t = m.metricas_teste || {}, c = m.configuracao_operacional || {}, n = x => x == null ? "—" : String(x.toFixed ? x.toFixed(3).replace(".", ",") : x);
  app.innerHTML = `<h1>Transparência</h1><p class="sub">Como o modelo foi construído, o que ele mede e onde ele erra.</p>
  <div class="card"><h2>Em resumo</h2><div class="grid"><div><span class="mut">Versão</span><br><b>${esc(m.versao_modelo)}</b></div><div><span class="mut">Dados de treino</span><br><b>${esc(m.dados?.registros)}</b> pessoas, ${esc(m.dados?.periodo?.join(" a "))}</div><div><span class="mut">Recall (graves detectados)</span><br><b>${n(t.recall_classe_1)}</b></div><div><span class="mut">Precisão (alertas corretos)</span><br><b>${n(t.precisao_classe_1)}</b></div><div><span class="mut">F2 / ROC-AUC</span><br><b>${n(t.f2_classe_1)} / ${n(t.roc_auc)}</b></div><div><span class="mut">Limiares médio / alto</span><br><b>${pct(c.limiar_medio)} / ${pct(c.limiar_alto)}</b></div></div>
  <p class="mut" style="max-width:75ch">O modelo prioriza não deixar passar casos graves (falso negativo é o erro mais custoso). Por isso gera mais alertas do que casos graves reais. Foi validado só com dados do Piauí.</p></div>
  <div class="card md">${md(String(card))}</div>`;
}

function viewPrivacy(app) {
  app.innerHTML = `<h1>Privacidade</h1><p class="sub">O que o sistema coleta, para quê, por quanto tempo e quem acessa.</p>
  <div class="card md"><h2>Dados da sua conta</h2><p>Nome, e-mail e senha. A senha é guardada com hash BCrypt, nunca em texto aberto. Servem apenas para identificar quem fez cada análise.</p>
  <h2>Dados dos casos analisados</h2><p>Tipo de envolvido, faixa etária (nunca a idade exata), tipo e idade do veículo, rodovia, quilômetro, hora, dia da semana, condições do local e traçado da via. <b>Não informe</b> nome, CPF, placa ou qualquer dado que identifique alguém. O formulário não pede esses dados.</p>
  <h2>Para que usamos</h2><p>Estimar o risco de ferimento grave ou óbito para apoiar a triagem do despacho. Não usamos para outras finalidades nem para decisões automáticas sem revisão humana.</p>
  <h2>O que fica registrado</h2><p>Cada predição guarda a entrada, a saída, a versão do modelo, o usuário e a data e hora. Excluir um caso é uma exclusão lógica: o histórico é preservado para auditoria.</p>
  <h2>Quem acessa</h2><ul><li><b>Operador:</b> vê apenas os próprios casos e predições.</li><li><b>Gestor/auditor:</b> vê o histórico geral, os pedidos de revisão e gerencia usuários.</li></ul>
  <h2>Seus direitos</h2><p>Você pode pedir revisão humana de qualquer resultado pelo botão na tela de resultado. O gestor analisa os pedidos na auditoria.</p>
  <h2>Por quanto tempo guardamos</h2><p>Este é um protótipo acadêmico: <b>ainda não há exclusão nem anonimização automática</b>. A política prevista para o uso real é:</p><ul><li><b>Predições e casos:</b> 2 anos e depois anonimização.</li><li><b>Contas desativadas:</b> 6 meses e depois anonimização do nome e do e-mail.</li><li><b>Registros de acesso:</b> 6 meses, quando forem implementados.</li></ul><h2>Encarregado de dados (DPO) e prazo de resposta</h2><p>No uso real, os pedidos de quem não usa o sistema iriam ao encarregado de dados do órgão, com resposta prevista em até 15 dias. No protótipo, o botão de revisão registra o pedido, que aparece para o gestor na auditoria.</p></div>`;
}

async function viewUsers(app) {
  const l = await api("GET", "/api/users");
  app.innerHTML = `<h1>Usuários</h1><p class="sub">Altere nome e perfil ou desative contas. Contas desativadas não entram no sistema.</p><div id="msg"></div>
  <div class="card scroll"><table><thead><tr><th>Nome</th><th>E-mail</th><th>Perfil</th><th>Situação</th><th>Criado em</th><th></th></tr></thead><tbody>${l.map(u => `<tr data-id="${u.id}"><td><input value="${esc(u.name)}" maxlength="120" aria-label="Nome"></td><td>${esc(u.email)}</td><td><select aria-label="Perfil"><option value="USER" ${u.role === "USER" ? "selected" : ""}>Operador</option><option value="ADMIN" ${u.role === "ADMIN" ? "selected" : ""}>Gestor</option></select></td><td>${u.active ? '<span class="tag t-baixo">Ativo</span>' : '<span class="tag t-alto">Desativado</span>'}</td><td>${fmtDate(u.createdAt)}</td><td class="row"><button class="btn sec" data-a="save">Salvar</button>${u.active && u.id !== S.user.id ? '<button class="btn sec" data-a="off">Desativar</button>' : ""}</td></tr>`).join("")}</tbody></table></div>`;
  app.querySelectorAll("button[data-a]").forEach(b => b.onclick = async () => {
    const tr = b.closest("tr"), id = tr.dataset.id;
    try {
      if (b.dataset.a === "off") { if (!confirm("Desativar esta conta?")) return; await api("DELETE", "/api/users/" + id); return route(); }
      await api("PUT", "/api/users/" + id, { name: tr.querySelector("input").value.trim(), role: tr.querySelector("select").value });
      $("#msg").innerHTML = '<div class="ok">Alterações salvas.</div>';
    } catch (e) { $("#msg").innerHTML = showErr(e); }
  });
}

route();