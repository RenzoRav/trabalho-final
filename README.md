# Gravidade de sinistros em rodovias federais

A API apoia a triagem da central de despacho da PRF. Para cada pessoa envolvida em um sinistro, estima a probabilidade de ferimento grave ou óbito e apresenta a faixa de risco e os fatores que mais influenciaram a estimativa. A decisão operacional cabe à equipe responsável.

O protótipo usa dados abertos de sinistros da PRF no Piauí, tratados em `notebooks/`. No conjunto de teste de 2.838 registros, o SVC 1.0.0 obteve F2 de 0,703 e recall de 0,854 para a classe grave. O uso em outras regiões e períodos exige validação. A preparação remove identificadores pessoais e usa faixa etária. Envie apenas os campos descritos no esquema da API. As contas, os casos e o histórico ficam sujeitos às permissões descritas abaixo. [Model card](docs/MODELCARD.md)

## Arquitetura

- O **Spring Boot** recebe as chamadas da aplicação, autentica com JWT, valida os casos e controla permissões.
- O **FastAPI** carrega `models/best_model.joblib` e `models/shap/background.joblib`, calcula a probabilidade e gera a explicação SHAP.
- O **PostgreSQL** armazena usuários, análises e predições. Cada predição registra uma cópia da entrada e da saída, a versão do modelo, o usuário e o horário. A exclusão lógica de uma análise preserva o histórico.

## Execução local no Windows

Pré-requisitos: **Java 21**, **Python 3.12 ou superior** e um **PostgreSQL** em execução. O Maven Wrapper instala o Maven se ele ainda não estiver disponível. Use o banco que você já criou. O padrão é `accident_db`; a aplicação cria ou atualiza as tabelas na inicialização.

1. Na raiz do repositório, abra um PowerShell e inicie a API do modelo. Se a pasta `.venv` já existir com as dependências instaladas, execute diretamente o comando do Uvicorn.

   ```powershell
   python -m venv .venv
   .\.venv\Scripts\python.exe -m pip install -r api-accident-severity\requirements.txt
   .\.venv\Scripts\python.exe -m uvicorn app:app --app-dir api-accident-severity --host 127.0.0.1 --port 8000
   ```

2. Em outro PowerShell, na raiz do repositório, defina as credenciais do banco e inicie o Spring. Guarde a chave JWT em local seguro se quiser reutilizá-la nos próximos processos.

   ```powershell
   $env:DB_URL = 'jdbc:postgresql://localhost:5432/accident_db'
   $env:DB_USER = 'postgres'
   $env:DB_PASSWORD = Read-Host 'Senha do PostgreSQL' -MaskInput
   $jwtKey = [byte[]]::new(32)
   [System.Security.Cryptography.RandomNumberGenerator]::Fill($jwtKey)
   $env:JWT_SECRET = [Convert]::ToBase64String($jwtKey)

   Set-Location accident-backend
   .\mvnw.cmd spring-boot:run
   ```

3. Confira [a API do modelo](http://localhost:8000/health), [a saúde do backend](http://localhost:8080/api/health) e [o Swagger do backend](http://localhost:8080/swagger-ui/index.html). No Swagger, cadastre-se em `POST /api/auth/register`, copie o campo `token`, autorize em **Authorize** e use o exemplo de `POST /api/predict`.

| Variável | Uso |
| --- | --- |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | URL JDBC, usuário e senha do PostgreSQL. O padrão da URL é `jdbc:postgresql://localhost:5432/accident_db`. |
| `JWT_SECRET` | Chave obrigatória em Base64. Use pelo menos 32 bytes aleatórios antes da codificação. |
| `JWT_EXPIRATION_MS` | Duração do token. O padrão é 3.600.000 ms (1 hora). |
| `PYTHON_API_URL` | Endereço do FastAPI. O padrão é `http://localhost:8000`. |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Par opcional para criar a conta de gestor na inicialização. Escolha um e-mail que ainda não foi cadastrado. |
| `CORS_ALLOWED_ORIGINS` | Origens do frontend separadas por vírgula, por exemplo `http://localhost:5173`. |
| `SERVER_PORT` | Porta do Spring, com padrão `8080`. |

## Endpoints e permissões

| Endpoint | Acesso e finalidade |
| --- | --- |
| `POST /api/auth/register`, `POST /api/auth/login` | Públicos. Recebem `email` e `password`. O cadastro também recebe `name` e cria um operador (`USER`). |
| `GET /api/health` | Público. Verifica a comunicação com o FastAPI e informa a versão carregada. |
| `GET /api/model`, `GET /api/model-card` | Operadores e gestores autenticados. |
| `POST /api/predict` | Cria a análise e registra a primeira predição em uma única chamada. |
| `POST /api/analyses`, `GET /api/analyses` | Cadastro e listagem dos casos ativos. Operadores listam os próprios casos. Gestores podem consultar todos. |
| `GET /api/analyses/{id}` | Detalhe para o proprietário ou gestor. |
| `PUT /api/analyses/{id}`, `DELETE /api/analyses/{id}` | Atualização e exclusão lógica pelo proprietário. |
| `POST /api/analyses/{id}/predictions`, `GET /api/analyses/{id}/predictions` | Nova execução pelo proprietário e histórico do caso para o proprietário ou gestor. |
| `GET /api/predictions`, `GET /api/predictions/{id}` | Histórico próprio para operadores e geral para gestores. A lista aceita `userId`, `risk`, `from` e `to`. Use datas ISO 8601, com início inclusivo e fim exclusivo. |
| `POST /api/predictions/{id}/review` | O solicitante registra um pedido de revisão humana na própria predição. O campo `reviewRequestedAt` mostra a data do pedido ao gestor. |
| `GET /api/users/me`, `GET /api/users/{id}`, `PUT /api/users/{id}` | Perfil próprio ou gestão de usuários por um administrador. |
| `GET /api/users`, `DELETE /api/users/{id}` | Gestão administrativa. A exclusão desativa a conta. |

Envie `Authorization: Bearer <token>` nos endpoints protegidos. Em caso de entrada inválida, a API retorna detalhes da validação e indica os campos que precisam de correção.

## Testes

Execute `.\mvnw.cmd test` no diretório `accident-backend`. A suíte usa MockMvc, H2 em memória e um cliente de modelo simulado para verificar autenticação, autorização, validação, tratamento de falhas, CRUD e persistência do histórico. Para validar a integração com PostgreSQL e o modelo real, inicie os dois serviços e faça uma predição pelo Swagger. Consulte `GET /api/predictions` com o mesmo token para confirmar a gravação.

## Fontes e uso de IA generativa

- [Dados abertos de sinistros da PRF](https://www.gov.br/prf/pt-br/acesso-a-informacao/dados-abertos)
- Dependências do backend em [pom.xml](accident-backend/pom.xml) e da API do modelo em [requirements.txt](api-accident-severity/requirements.txt).
<<<<<<< HEAD
- O ChatGPT Codex foi usado na implementação e revisão do backend, na documentação e nos testes de endpoints.
=======
- Nesta etapa de integração, o ChatGPT Codex foi usado para revisão e testes.
>>>>>>> 4e770654f46190e3b85af4896dd509ea6d27c1d3
