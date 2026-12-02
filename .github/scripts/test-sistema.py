from shutil import which
from urllib.parse import urlsplit
from playwright.sync_api import expect, sync_playwright

FRONT = "http://localhost:5173"
BACK = "http://localhost:8080"
MODEL = "http://127.0.0.1:8000"
PASSWORD = "Validacao-CI-123"
SAMPLE = {
    "tipo_envolvido": "Condutor", "tipo_veiculo": "Automóvel", "tipo_acidente": "Colisão traseira",
    "br": "BR-316", "dia_semana": "sábado", "fase_dia": "Plena Noite",
    "condicao_metereologica": "Nublado", "tipo_pista": "Simples", "uso_solo": "Sim",
    "faixa_etaria": "45-59", "hora": 1, "trecho_km": 410, "idade_veiculo": 28,
    **{f"tracado_{k}": int(k == "reta") for k in (
        "aclive", "curva", "declive", "em_obras", "intersecao_de_vias", "ponte",
        "reta", "retorno_regulamentado", "rotatoria", "viaduto", "outros"
    )},
}

def check(response, status):
    assert response.status == status, (response.url, response.status, response.text()[:500])
    return response

def api(ctx, method, path, status, token=None, data=None):
    headers = {"Authorization": "Bearer " + token} if token else {}
    return check(ctx.fetch(BACK + path, method=method, headers=headers, data=data), status)

def report(message):
    print("PASS:", message, flush=True)

with sync_playwright() as pw:
    api_ctx = pw.request.new_context()
    assert check(api_ctx.get(MODEL + "/health"), 200).json()["model_name"] == "svc"
    assert check(api_ctx.get(MODEL + "/model"), 200).json()["versao_modelo"] == "1.0.0"
    check(api_ctx.get(MODEL + "/model-card"), 200)
    check(api_ctx.get(MODEL + "/openapi.json"), 200)
    check(api_ctx.post(MODEL + "/predict", data={**SAMPLE, "hora":24}), 422)
    report("FastAPI real: saúde, metadados, model card, OpenAPI, validação 422")
    api(api_ctx, "GET", "/swagger-ui/index.html", 200)
    api(api_ctx, "GET", "/v3/api-docs", 200)
    api(api_ctx, "GET", "/api/predictions", 401)
    other = api(api_ctx, "POST", "/api/auth/register", 201, data={
        "name":"Outro operador", "email":"other@example.com", "password":PASSWORD
    }).json()["token"]

    browser = pw.chromium.launch(executable_path=which("google-chrome"))
    page = browser.new_page()
    page.set_default_timeout(15000)
    errors = []
    page.on("pageerror", lambda error: errors.append(str(error)))
    assets = {}
    page.on("response", lambda r: assets.update({urlsplit(r.url).path: r.status}) if r.url.startswith(FRONT) else None)
    page.route("https://fonts.googleapis.com/**", lambda route: route.abort())
    page.goto(FRONT + "/Index.html")
    expect(page.get_by_role("heading", name="Entrar", exact=True)).to_be_visible()
    assert assets.get("/app.js") == 200 and assets.get("/style.css") == 200, assets
    page.get_by_role("link", name="Privacidade").click()
    expect(page.get_by_role("heading", name="Privacidade", exact=True)).to_be_visible()
    page.goto(FRONT + "/Index.html#/login")
    page.get_by_role("button", name="Criar conta").click()
    page.locator('[name="name"]').fill("Operador CI")
    page.locator('[name="email"]').fill("operator@example.com")
    page.locator('[name="password"]').fill(PASSWORD)
    page.locator("#f button").click()
    expect(page.get_by_role("heading", name="Nova predição", exact=True)).to_be_visible()
    operator = page.evaluate("sessionStorage.getItem('token')")
    operator_id = api(api_ctx, "GET", "/api/users/me", 200, operator).json()["id"]
    api(api_ctx, "GET", "/api/users", 403, operator)
    api(api_ctx, "POST", "/api/predict", 400, operator, {**SAMPLE, "hora":24})

    page.get_by_role("button", name="Estimar risco").click()
    expect(page.get_by_role("alert")).to_contain_text("Corrija os campos")
    for key, value in SAMPLE.items():
        if key.startswith("tracado_"):
            if value:
                page.locator(f'[name="{key}"]').check()
        elif isinstance(value, str):
            page.locator(f'[name="{key}"]').select_option(label=value)
        else:
            page.locator(f'[name="{key}"]').fill(str(value))
    page.get_by_role("button", name="Estimar risco").click()
    expect(page.get_by_role("heading", name="Resultado da análise")).to_be_visible(timeout=45000)
    expect(page.get_by_text("Risco médio", exact=True)).to_be_visible()
    expect(page.locator(".fac")).to_have_count(5)
    prediction_id = int(urlsplit(page.url).fragment.rsplit("/",1)[-1])
    detail = api(api_ctx, "GET", f"/api/predictions/{prediction_id}", 200, operator).json()
    assert abs(detail["result"]["probability"] - 0.11996905969465448) < 0.0001
    api(api_ctx, "GET", f"/api/predictions/{prediction_id}", 404, other)
    report("Navegador, assets, cadastro, JWT, CORS, validação e predição real via Feign com 5 fatores SHAP")
    page.get_by_role("button", name="Solicitar revisão humana").click()
    expect(page.get_by_text("Pedido registrado em")).to_be_visible()
    page.get_by_role("link", name="Meu histórico").click()
    expect(page.get_by_role("link", name="Abrir")).to_be_visible()
    page.get_by_role("link", name="Transparência").click()
    expect(page.get_by_role("heading", name="Transparência")).to_be_visible()
    expect(page.get_by_text("1.0.0", exact=True).first).to_be_visible()

    case = api(api_ctx, "POST", "/api/analyses", 201, operator, SAMPLE).json()["id"]
    api(api_ctx, "GET", f"/api/analyses/{case}", 404, other)
    api(api_ctx, "POST", f"/api/analyses/{case}/predictions", 201, operator)
    api(api_ctx, "PUT", f"/api/analyses/{case}", 200, operator, {**SAMPLE, "hora":2})
    api(api_ctx, "POST", f"/api/analyses/{case}/predictions", 201, operator)
    history = api(api_ctx, "GET", f"/api/analyses/{case}/predictions", 200, operator).json()
    assert sorted(row["request"]["hora"] for row in history) == [1,2]
    api(api_ctx, "DELETE", f"/api/analyses/{case}", 204, operator)
    api(api_ctx, "GET", f"/api/analyses/{case}", 404, operator)
    api(api_ctx, "GET", f"/api/predictions/{history[0]['id']}", 200, operator)
    report("CRUD de análises, autorização por proprietário e histórico imutável após edição e exclusão lógica")

    page.get_by_role("button", name="Sair").click()
    expect(page.get_by_role("heading", name="Entrar", exact=True)).to_be_visible()
    page.locator('[name="email"]').fill("admin@example.com")
    page.locator('[name="password"]').fill(PASSWORD)
    page.locator("#f button").click()
    expect(page.get_by_role("heading", name="Nova predição")).to_be_visible()
    page.get_by_role("link", name="Auditoria").click()
    expect(page.get_by_role("heading", name="Auditoria")).to_be_visible()
    expect(page.get_by_text("1 com revisão solicitada")).to_be_visible()
    page.locator('[name="risk"]').select_option("medio")
    page.get_by_role("button", name="Filtrar").click()
    expect(page.locator(f'a[href="#/result/{prediction_id}"]')).to_be_visible()
    admin = page.evaluate("sessionStorage.getItem('token')")
    assert len(api(api_ctx, "GET", f"/api/predictions?userId={operator_id}&from=2000-01-01T00:00:00Z", 200, admin).json()) == 3
    page.get_by_role("link", name="Usuários").click()
    row = page.get_by_role("row").filter(has_text="operator@example.com")
    row.get_by_role("textbox", name="Nome").fill("Operador atualizado")
    row.get_by_role("button", name="Salvar").click()
    expect(page.get_by_text("Alterações salvas.")).to_be_visible()
    page.once("dialog", lambda dialog: dialog.accept())
    row.get_by_role("button", name="Desativar").click()
    expect(row.get_by_text("Desativado")).to_be_visible()
    api(api_ctx, "GET", "/api/users/me", 401, operator)
    assert not errors, errors
    report("Histórico, revisão humana, transparência, privacidade, filtros, perfil ADMIN e desativação de conta")
    browser.close()
