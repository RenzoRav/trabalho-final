# Documento de Governança de Dados

**Sistema:** Triagem de gravidade de sinistros em rodovias federais (PRF, Piauí)
**Variante:** A: *a pessoa envolvida sofrerá ferimento grave ou óbito?* (unidade de análise: pessoa envolvida)
**Versão do documento:** 1.0 · dezembro/2026
**Artefatos relacionados:** [`notebooks/01_eda.ipynb`](../notebooks/01_eda.ipynb), [`notebooks/02_etl.ipynb`](../notebooks/02_etl.ipynb), [`data_processed/metadados.json`](../data_processed/metadados.json), [`data_processed/relatorio_qualidade.csv`](../data_processed/relatorio_qualidade.csv), [Model card](MODELCARD.md)

---

## 0. Contexto, finalidade e base legal

| Item | Definição |
|---|---|
| **Finalidade** | Estimar, para cada pessoa envolvida em um sinistro, a probabilidade de lesão grave ou óbito, para apoiar a **priorização do despacho de resgate** e o **planejamento da fiscalização**. O sistema é apoio à decisão: a decisão final é sempre humana. |
| **Usuários** | Operadores da central de despacho (perfil `USER`) e gestores/auditores (perfil `ADMIN`). |
| **Fonte** | Dados Abertos da PRF: acidentes agrupados por pessoa, todas as causas e tipos (CSV anual, layout descrito no dicionário oficial em `docs/`). |
| **Recorte** | UF = PI; 01/01/2022 a 31/10/2026; 14.193 pessoas após o tratamento. |
| **Base legal (uso real pela PRF)** | Art. 7º, III e art. 23 da LGPD (execução de políticas públicas pela administração pública). Para o dado de saúde inferido (lesão grave/óbito): art. 11, II, "b" (políticas públicas) e "e" (proteção da vida e da incolumidade física). Os dados de origem são de acesso público, e o tratamento respeita a finalidade, a boa-fé e o interesse público que justificaram a publicação (art. 7º, §3º). |
| **Uso acadêmico** | Os dados são usados apenas para este trabalho. É proibida qualquer tentativa de reidentificação, mesmo para teste. |

---

## 1. Catálogo e dicionário de dados

### 1.1 Base tratada entregue ao modelo (`sinistros_pi_pessoa.parquet`)

**Responsável pelo conjunto (Data Steward):** João Pedro Balduino Leitão (EDA, ETL e governança). **Origem:** CSVs da PRF 2022–2026, processados pelo `02_etl.ipynb`. O "% faltante" é medido **após** a ETL; o pipeline do modelo imputa esses valores.

| Coluna | Descrição | Tipo | Origem (coluna PRF → transformação) | Valores válidos | % faltante |
|---|---|---|---|---|---|
| `id` | Identificador do sinistro. **Controle, não é feature**: usado só para agrupar pessoas do mesmo sinistro na validação cruzada | inteiro | `id` (sem alteração) | inteiro positivo | 0,00 |
| `ano_arquivo` | Ano do arquivo de origem. **Controle, não é feature**: linhagem e separação temporal | inteiro | nome do arquivo CSV | 2022–2026 | 0,00 |
| `tipo_envolvido` | Papel da pessoa no sinistro | categórico | `tipo_envolvido`; testemunhas removidas (sem desfecho) | Condutor, Passageiro, Pedestre, Cavaleiro | 0,00 |
| `faixa_etaria` | Faixa de idade da pessoa | categórico ordinal | `idade` → inválidas (fora de 0–100; condutor < 14) viram nulo → faixas | 0-17, 18-29, 30-44, 45-59, 60+ | 1,70 |
| `tipo_veiculo` | Tipo do veículo em que a pessoa estava | categórico | `tipo_veiculo`; pedestre/cavaleiro → "Sem veículo"; categorias com < 30 pessoas → "Outros" | Automóvel, Bicicleta, Caminhonete, Caminhão, Caminhão-trator, Camioneta, Micro-ônibus, Motocicleta, Motoneta, Ônibus, Utilitário, Sem veículo, Outros | 0,27 |
| `idade_veiculo` | Idade do veículo em anos | numérico | `ano_arquivo − ano_fabricacao_veiculo`; ano 0 ou fora de 1950–ano do acidente → nulo | 0–76 (observado: 0–59) | 8,82 |
| `tipo_acidente` | Tipo do sinistro (primeiro evento) | categórico | `tipo_acidente` da linha com `ordem_tipo_acidente = 1`; raras → "Outros" | 15 categorias + Outros (lista em `metadados.json`) | 0,00 |
| `br` | Rodovia federal | categórico | `br` → texto "BR-nnn"; raras → "Outros" | BR-135, BR-20, BR-222, BR-230, BR-235, BR-316, BR-343, BR-402, BR-407, Outros | 0,00 |
| `trecho_km` | Início do trecho de 10 km onde ocorreu o sinistro | numérico | `km` → `floor(km/10)*10` (generalização) | 0–650, múltiplos de 10 | 0,00 |
| `hora` | Hora cheia do sinistro | inteiro | `horario` (hh:mm:ss) → só a hora (generalização) | 0–23 | 0,00 |
| `dia_semana` | Dia da semana | categórico | `dia_semana` | segunda-feira … domingo | 0,00 |
| `fase_dia` | Fase do dia | categórico | `fase_dia` | Amanhecer, Pleno dia, Anoitecer, Plena Noite | 0,00 |
| `condicao_metereologica` | Condição do tempo | categórico | `condicao_metereologica`; "Ignorado" → nulo; raras → "Outros" | Céu Claro, Sol, Nublado, Chuva, Garoa/Chuvisco, Nevoeiro/Neblina, Outros | 1,07 |
| `tipo_pista` | Quantidade de faixas | categórico | `tipo_pista` | Simples, Dupla, Múltipla | 0,00 |
| `uso_solo` | Área urbana? | categórico | `uso_solo` (Sim = urbano) | Sim, Não | 0,00 |
| `tracado_*` (11 colunas) | Características do traçado (uma coluna por valor) | binário | `tracado_via` (vários valores separados por ";") → uma coluna 0/1 por valor; Túnel e Desvio Temporário → `tracado_outros` | 0 ou 1 | 0,00 |
| `grave_ou_obito` | **Alvo**: 1 = Lesões Graves ou Óbito; 0 = Ileso ou Lesões Leves | binário | `estado_fisico`; "Não Informado" removido | 0 ou 1 (23,8% de positivos) | 0,00 |

As 11 colunas de traçado são: `tracado_aclive`, `tracado_curva`, `tracado_declive`, `tracado_em_obras`, `tracado_intersecao_de_vias`, `tracado_ponte`, `tracado_reta`, `tracado_retorno_regulamentado`, `tracado_rotatoria`, `tracado_viaduto`, `tracado_outros`.

A lista oficial de categorias válidas de cada coluna fica em `data_processed/metadados.json` e é regerada a cada execução da ETL.

### 1.2 Colunas da fonte que **não** foram usadas

| Motivo | Colunas |
|---|---|
| Revelam o alvo (vazamento) | `estado_fisico`, `ilesos`, `feridos_leves`, `feridos_graves`, `mortos`, `classificacao_acidente` |
| Indisponível no despacho | `causa_acidente` (causa presumível, definida pelo policial após análise do local) |
| Sem informação após o recorte | `uf`, `regional`, `causa_principal`, `ordem_tipo_acidente` (constantes), `delegacia`, `uop` (administrativas) |
| Identificação (LGPD) | `pesid`, `id_veiculo`, `marca`, `latitude`, `longitude`, `municipio`, `data_inversa` |
| Princípio da necessidade (LGPD) | `sexo` (dado pessoal com associação desprezível com o alvo: 24,1% x 22,7%) |
| Sem valor para o usuário | `sentido_via` |

A justificativa detalhada de cada uma está nos tópicos 6 a 8 do `01_eda.ipynb`.

### 1.3 Dados gerados pelo sistema (banco PostgreSQL)

**Responsável (Data Custodian):** equipe de TI que opera o sistema.

| Tabela.coluna | Descrição | Tipo | Valores válidos |
|---|---|---|---|
| `users.name` | Nome do usuário | texto | 1–120 caracteres |
| `users.email` | E-mail de login (minúsculas, único) | texto | e-mail válido, ≤ 254 |
| `users.password` | **Hash BCrypt** da senha | texto | hash BCrypt (senha original de 8–72 bytes) |
| `users.role` | Perfil | enum | `USER` (operador), `ADMIN` (gestor/auditor) |
| `users.active` | Conta ativa (exclusão lógica) | booleano | true/false |
| `analyses.request_data` | Dados do caso (JSON com os 24 campos do esquema de entrada) | texto JSON | esquema `AccidentRequest` |
| `analyses.deleted_at` | Data da exclusão lógica | data/hora | nulo = ativo |
| `predictions.request_data` / `response_data` | Cópia da entrada e da saída do modelo | texto JSON | — |
| `predictions.probability` | Probabilidade estimada | decimal | 0–1 |
| `predictions.risk` | Faixa de risco | texto | baixo, medio, alto |
| `predictions.model_version` | Versão do modelo usado | texto | ex.: 1.0.0 |
| `predictions.created_at` | Data/hora da predição | data/hora | — |
| `predictions.review_requested_at` | Data do pedido de revisão humana | data/hora | nulo = sem pedido |

---

## 2. Classificação dos dados

**Níveis de confidencialidade adotados:**
- **Público:** pode ser divulgado sem restrição.
- **Interno:** uso da equipe e do órgão.
- **Confidencial:** acesso só por perfil autorizado, com registro.
- **Restrito:** acesso mínimo, só sistemas e responsáveis técnicos, nunca exibido.

### 2.1 Atributos da base tratada

| Atributo | LGPD | Confidencialidade | Observação |
|---|---|---|---|
| `grave_ou_obito` | **Pessoal sensível** (dado de saúde, art. 5º, II) | **Confidencial** | Revela a condição de saúde de uma pessoa |
| `faixa_etaria` | Pessoal (generalizado) | Interno | Quase-identificador; já generalizado em faixas |
| `tipo_envolvido` | Pessoal | Interno | Quase-identificador |
| `tipo_veiculo`, `idade_veiculo` | Pessoal (indireto) | Interno | Quase-identificadores em combinação |
| `br`, `trecho_km`, `hora`, `dia_semana` | Não pessoal isoladamente; quase-identificador em combinação | Interno | Combinados, apontam o sinistro (ver 3.2) |
| `fase_dia`, `condicao_metereologica`, `tipo_pista`, `uso_solo`, `tracado_*`, `tipo_acidente` | Não pessoal | Público | Características da via e do evento |
| `id` | Pessoal (pseudônimo do sinistro) | Confidencial | Permite ligar ao registro público original; não entra no modelo nem na API |
| `ano_arquivo` | Não pessoal | Público | — |

### 2.2 Atributos da fonte removidos (classificados antes da remoção)

| Atributo | LGPD | Por que foi removido |
|---|---|---|
| `pesid` | Pessoal (identificador da pessoa) | Identificador direto |
| `idade` (exata) | Pessoal | Substituída por faixa etária |
| `sexo` | Pessoal | Necessidade: não ajuda a prever |
| `latitude`, `longitude` | Pessoal em combinação | Localização exata do sinistro |
| `data_inversa`, `horario` (exato) | Pessoal em combinação | Data e minuto exatos identificam o evento |
| `municipio` | Pessoal em combinação | Redundante e aumenta a reidentificação |
| `marca` (marca/modelo) | Pessoal em combinação | ~2 mil valores, quase identifica o veículo |
| `estado_fisico` e indicadores | **Pessoal sensível** (saúde) | Origem do alvo (vazamento) |

### 2.3 Dados do sistema

| Dado | LGPD | Confidencialidade |
|---|---|---|
| `users.name`, `users.email` | Pessoal (do operador/gestor) | Confidencial |
| `users.password` (hash) | Pessoal (credencial) | **Restrito** |
| `analyses.request_data`, `predictions.request_data` | Pessoal (pessoa envolvida, indireto) | Confidencial |
| `predictions.response_data`, `probability`, `risk` | **Pessoal sensível (inferência sobre saúde)** | Confidencial |
| `predictions.created_at` | Pessoal em combinação | Confidencial |
| `JWT_SECRET`, `DB_PASSWORD` | — (segredo técnico) | **Restrito** |
| Modelo, métricas, model card | Não pessoal | Público |
| `metadados.json`, `relatorio_qualidade.csv` | Não pessoal | Interno |

**Atenção para o uso real:** em operação, a predição é feita na hora do sinistro. Assim, o `created_at` da predição funciona como a **data e hora exatas do evento**, e junto com rodovia e trecho identifica a ocorrência. Por isso o histórico de predições é **Confidencial**: só o próprio operador e o gestor têm acesso (ver seção 6).

---

## 3. Proteção dos dados pessoais

### 3.1 O que identifica uma pessoa

| Tipo | Atributos |
|---|---|
| **Identificadores diretos** | `pesid` (e, no sistema, `users.email` / `users.name` do operador) |
| **Quase-identificadores** (identificam em combinação) | idade, sexo, data, horário, latitude/longitude, município, km, rodovia, marca/modelo do veículo, tipo de envolvido |
| **Atributo sensível** | estado físico (lesão grave/óbito) |

### 3.2 Medição do risco de reidentificação

Porcentagem de pessoas **únicas** (k = 1) na base, para cada combinação de quase-identificadores, antes e depois do tratamento (14.193 pessoas):

| Combinação | Pessoas únicas | k < 5 |
|---|---|---|
| **Bruto:** idade + sexo + data + horário + município | **96,5%** | 99,8% |
| **Bruto:** idade + sexo + latitude/longitude | 87,7% | 98,9% |
| **Tratado:** faixa etária + tipo de envolvido + tipo de veículo | **0,1%** | 0,4% |
| **Tratado:** + rodovia | 1,4% | 5,1% |
| **Tratado:** + rodovia + trecho + hora + dia da semana + ano | 84,0% | 97,6% |

**Leitura:**
- **Os atributos da pessoa ficaram bem protegidos.** Faixa etária + papel + veículo deixa só 0,1% de registros únicos.
- **O contexto do sinistro continua específico.** Rodovia + trecho + hora + dia + ano quase identifica o *acidente*, porque acidentes são raros em cada trecho e hora. Isso é inerente ao problema: o local e a hora são justamente o que o despacho precisa usar.
- **Risco residual aceito, com justificativa:** a fonte (dados abertos da PRF) já publica o mesmo sinistro com **mais detalhe** (data, minuto, coordenadas, idade exata, sexo e estado físico). A base tratada **não acrescenta** nenhuma informação ao que já é público; ela remove e generaliza. Mesmo assim, aplicamos as medidas abaixo e mantemos a base e o histórico do sistema com acesso controlado.

### 3.3 Medidas aplicadas

| Medida | Atributo | Princípio LGPD (art. 6º) |
|---|---|---|
| **Remoção** | `pesid`, `id_veiculo`, `latitude`, `longitude`, `data_inversa`, `municipio`, `marca`, `sexo`, `sentido_via`, `causa_acidente`, colunas de vazamento, administrativas e constantes | Necessidade (III), finalidade (I) |
| **Generalização** | `idade` → `faixa_etaria` (5 faixas); `horario` → `hora`; `km` → `trecho_km` (10 km, na ETL e também na entrada da API, antes de gravar); `ano_fabricacao` → `idade_veiculo` | Necessidade (III), segurança (VII) |
| **Agrupamento em faixas e categorias** | Faixas etárias; categorias com < 30 pessoas → "Outros" (`tipo_veiculo`, `tipo_acidente`, `br`, `condicao_metereologica`, traçado) | Necessidade (III), segurança (VII) |
| **Pseudonimização** | `id` (sinistro) mantido só como chave de agrupamento, fora das features, da API e do banco do sistema | Segurança (VII), prevenção (VIII) |
| **Minimização na coleta** | O formulário do sistema não tem campos de nome, CPF, placa nem texto livre, e a tela de Privacidade orienta a não informar esses dados | Necessidade (III), transparência (VI) |
| **Separação de ambientes** | Dados brutos não são versionados (`.gitignore`); só o código que os obtém e trata | Segurança (VII) |

### 3.4 Justificativa de cada atributo mantido no modelo

| Atributo | Por que é necessário para a finalidade |
|---|---|
| `tipo_veiculo` | Maior associação com o alvo (V de Cramér 0,45; 48% da importância SHAP): moto e bicicleta ~45–60% de graves × carro ~10% |
| `tipo_envolvido` | Pedestre tem 78,6% de casos graves; muda a prioridade do resgate |
| `tipo_acidente` | Atropelamento 50% e colisão frontal 35% × engavetamento 4%; informado no chamado |
| `faixa_etaria` | Pouca força isolada, mas interage com o papel (ex.: pedestre idoso); mantida **generalizada** |
| `idade_veiculo` | Veículos mais velhos nos casos graves (mediana 11 × 8 anos); 9,5% da importância SHAP |
| `br`, `trecho_km` | Trechos com risco diferente (BR-235: 56% × BR-343: 21%); essencial para o planejamento da fiscalização; mantidos **generalizados** |
| `hora`, `fase_dia`, `dia_semana` | Noite/madrugada e fim de semana têm mais casos graves (~27% × ~20–22%) |
| `tipo_pista`, `uso_solo`, `tracado_*` | Pista simples e área rural têm mais casos graves; ponte, rotatória e viaduto têm menos |
| `condicao_metereologica` | Associação fraca, mas é informação do chamado e pode interagir com traçado e fase do dia; dado não pessoal |

### 3.5 Pendências recomendadas

1. **Pseudonimizar o `id`** na ETL (trocar o número da PRF por um código sequencial interno). Hoje o `id` original permite ligar o registro ao dado público. A troca não muda o treino, porque o agrupamento continua o mesmo.
2. **Avaliar um trecho de km maior** (por exemplo, 50 km) se a fiscalização não precisar de 10 km de precisão.
3. **Não publicar a base tratada** fora do repositório acadêmico em uso real. Em produção, o `data_processed/` deve ficar em armazenamento interno.

---

## 4. Qualidade de dados

### 4.1 Regras por dimensão e onde são verificadas

| # | Dimensão | Regra | ETL | API (Spring) | API (Python) |
|---|---|---|---|---|---|
| Q1 | Acurácia | Idade entre 0 e 100 (na API: faixa etária na lista válida) | ✅ | ✅ `@Pattern` | ✅ `Literal` |
| Q2 | Acurácia | Ano de fabricação entre 1950 e o ano do acidente → idade do veículo de 0 a 76 | ✅ | ✅ `@PositiveOrZero @DecimalMax` | ✅ `ge=0` |
| Q3 | Acurácia | Hora no formato válido → hora inteira de 0 a 23 | ✅ | ✅ `@Min(0) @Max(23)` | ✅ `ge=0, le=23` |
| Q4 | Acurácia | km ≥ 0 (na API, também < 660) | ✅ | ✅ `@PositiveOrZero @DecimalMax` | ✅ `ge=0` |
| Q5 | Acurácia | Rodovia no padrão `BR-nnn` ou "Outros" | ✅ | ✅ `@Pattern` | ✅ `pattern` |
| Q6 | Acurácia | Dia da semana na lista válida | ✅ | ✅ `@Pattern` | ✅ `Literal` |
| Q7 | Acurácia | Traçado só 0 ou 1 | ✅ | ✅ `@Min(0) @Max(1)` | ✅ `ge=0, le=1` |
| Q8 | Acurácia | Números finitos (sem infinito/NaN) | ✅ | ✅ `@AssertTrue` | ✅ `allow_inf_nan=False` |
| Q9 | Completude | Rodovia e km preenchidos (sem local, o registro sai) | ✅ | ✅ `@NotNull/@NotBlank` | ✅ obrigatório |
| Q10 | Completude | Campos obrigatórios: envolvido, tipo de acidente, rodovia, dia, fase, pista, uso do solo, hora, km, traçados | ✅ | ✅ | ✅ |
| Q11 | Completude | Opcionais (veículo, clima, faixa etária, idade do veículo) podem faltar e são imputados no pipeline | ✅ | ✅ | ✅ |
| Q12 | Consistência | Condutor com 14 anos ou mais | ✅ | — (a API recebe faixa, não idade) | — |
| Q13 | Consistência | Pedestre/cavaleiro → tipo de veículo "Sem veículo"; condutor/passageiro → em um veículo | ✅ | ✅ `@AssertTrue` | — (o Spring barra antes) |
| Q14 | Consistência | Ausência de informação sempre como nulo (sem "Ignorado"/"Não Informado") | ✅ | ⚠️ aceita qualquer texto | ⚠️ aceita qualquer texto |
| Q15 | Consistência | Esquema idêntico entre os arquivos anuais | ✅ `assert` | — | — |
| Q16 | Consistência | Uma linha por pessoa (`pesid` único) | ✅ `assert` | — | — |
| Q17 | Consistência | Sem campos extras e sem conversão automática de tipo | — | ✅ `fail-on-unknown-properties`, `accept-float-as-int=false` | ✅ `extra="forbid"`, `strict=True` |
| Q18 | Tempestividade | Ano do acidente entre 2022 e o ano atual; data dentro do ano do arquivo | ✅ | — | — |
| Q19 | Tempestividade | Registro da defasagem do dado mais recente (27 dias na última execução) | ✅ | — | — |
| Q20 | Tempestividade | Toda predição registra data/hora e versão do modelo | — | ✅ | ✅ |
| Q21 | Consistência | Fase do dia compatível com a hora (Amanhecer 3–7h, Pleno dia 5–18h, Anoitecer 16–19h, Plena Noite 17–5h) | ⚠️ não aplicada: 131 registros (0,9%) fora da regra no treino | ✅ `@AssertTrue` | — (o Spring barra antes) |
| Q22 | Consistência | "Sol" não ocorre em Plena Noite | ⚠️ não aplicada: 2 registros | ✅ `@AssertTrue` | — |
| Q23 | Consistência | Traçado: ao menos um valor; nunca reta + curva nem subida + descida | Sem violações na base | ✅ `@AssertTrue` | — |
| Q24 | Consistência | Quem está sem veículo não tem idade do veículo | Sem violações na base | ✅ `@AssertTrue` | — |

Quando a entrada viola uma regra, a API responde **400** com a lista de campos inválidos (`errors: [{field, message}]`) no padrão ProblemDetail (RFC 7807).

**Lacuna encontrada e recomendação:** as categorias (`tipo_envolvido`, `tipo_veiculo`, `tipo_acidente`, `fase_dia`, `tipo_pista`, `uso_solo`, `condicao_metereologica`) são aceitas na API como **qualquer texto** de até 120 caracteres. O `OneHotEncoder(handle_unknown="ignore")` evita que o modelo quebre, mas um valor digitado errado vira "categoria desconhecida" **sem aviso**. Recomendação: validar essas colunas contra a lista de `metadados.json` (enum no Pydantic e `@Pattern` no Spring) e também aplicar a regra Q14 na entrada.

### 4.2 Relatório antes × depois (gerado pela ETL)

Arquivo: `data_processed/relatorio_qualidade.csv`. Antes = 14.264 pessoas com desfecho conhecido; depois = 14.193.

| Dimensão | Regra | Violações antes | % antes | Violações depois | % depois |
|---|---|---|---|---|---|
| Acurácia | Idade entre 0 e 100 | 16 | 0,11 | 0 | 0,00 |
| Acurácia | Ano de fabricação entre 1950 e o ano do acidente | 848 | 5,95 | 0 | 0,00 |
| Acurácia | Horário no formato hh:mm:ss | 0 | 0,00 | 0 | 0,00 |
| Completude | Local (br e km) preenchido | 71 | 0,50 | 0 | 0,00 |
| Completude | Idade preenchida | 222 | 1,56 | 241 | 1,70 |
| Completude | Tipo de veículo preenchido | 406 | 2,85 | 39 | 0,27 |
| Completude | Ano de fabricação preenchido | 406 | 2,85 | 1.252 | 8,82 |
| Consistência | Condutor com 14 anos ou mais | 3 | 0,02 | 0 | 0,00 |
| Consistência | Pedestre/cavaleiro com "Sem veículo" | 367 | 2,57 | 0 | 0,00 |
| Consistência | Ausência de informação sempre como nulo | 152 | 1,07 | 0 | 0,00 |
| Tempestividade | Ano entre 2022 e o ano atual | 0 | 0,00 | 0 | 0,00 |

**Leitura:** acurácia, consistência e tempestividade ficaram sem violações. A completude do ano de fabricação "piora" (406 → 1.252 nulos) **de propósito**: os 848 valores `0` eram um código falso de "sem informação". Trocá-los por nulo torna o dado honesto e deixa o pipeline imputar corretamente. Da mesma forma, 19 idades inválidas viraram nulo (222 → 241).

---

## 5. Papéis e responsabilidades (sistema em uso real)

### 5.1 Governança de dados

| Papel | Quem seria | Responsabilidades |
|---|---|---|
| **Data Owner** (dono do dado) | **Diretoria de Operações da PRF** (ou a Superintendência da PRF no Piauí, para o recorte estadual) | Decide para que os dados podem ser usados; aprova o uso do modelo na triagem; define quem pode acessar; aprova a política de retenção; responde pelo dado perante o órgão |
| **Data Steward** (curador) | **Analista de dados da área de estatística/inteligência da PRF**. No projeto: João Pedro (EDA/ETL/governança) | Mantém o catálogo e o dicionário; define e monitora as regras de qualidade; aprova mudanças na ETL; valida a classificação e as medidas de proteção; acompanha o relatório antes × depois a cada atualização |
| **Data Custodian** (custodiante) | **Equipe de TI/infraestrutura** que hospeda o sistema (PRF ou empresa contratada) | Opera banco, servidores e backups; aplica criptografia, controle de acesso e registros; guarda os segredos (`JWT_SECRET`, senha do banco); executa a retenção e o descarte; responde a incidentes |

### 5.2 Agentes de tratamento da LGPD

| Agente | Quem seria | Responsabilidades |
|---|---|---|
| **Controlador** (art. 5º, VI) | **Polícia Rodoviária Federal** (órgão público) | Decide a finalidade e os meios do tratamento; define a base legal; elabora o Relatório de Impacto (RIPD), recomendado por envolver dado de saúde e decisão automatizada; responde perante a ANPD e os titulares |
| **Operador** (art. 5º, VII) | **Empresa ou equipe de TI que desenvolve e hospeda o sistema** sob contrato | Trata os dados só conforme as instruções do controlador; mantém as medidas de segurança; avisa o controlador de incidentes; não usa os dados para outra finalidade |
| **Encarregado / DPO** (art. 5º, VIII; art. 41) | **Encarregado de dados pessoais da PRF**, com canal publicado (ouvidoria / Fala.BR) | Recebe reclamações e pedidos dos titulares; orienta a equipe sobre a LGPD; é o contato com a ANPD; acompanha os pedidos de revisão de decisão automatizada |

---

## 6. Segurança e controle de acesso

### 6.1 Matriz de papéis × recursos

Legenda: ✅ permitido · 🔸 só os próprios registros · ❌ negado.

| Recurso | Público (sem login) | Operador (`USER`) | Gestor/Auditor (`ADMIN`) | Custodian (TI) |
|---|---|---|---|---|
| Cadastro e login | ✅ | ✅ | ✅ | — |
| Verificar saúde do sistema (`/api/health`) | ✅ | ✅ | ✅ | ✅ |
| **Realizar predição** (`POST /api/predict`) | ❌ | ✅ | ✅ | ❌ |
| Cadastrar, editar e excluir caso (`/api/analyses`) | ❌ | 🔸 | 🔸 editar/excluir; ✅ consultar todos | ❌ |
| Rodar nova predição para um caso | ❌ | 🔸 | 🔸 | ❌ |
| **Consultar histórico de predições** | ❌ | 🔸 | ✅ todos, com filtros | ❌ |
| Solicitar revisão humana | ❌ | 🔸 | 🔸 | ❌ |
| Ver pedidos de revisão (auditoria) | ❌ | ❌ | ✅ | ❌ |
| Gerenciar usuários (listar, perfil, desativar) | ❌ | ❌ (só o próprio nome) | ✅ (não altera a si mesmo) | ❌ |
| **Documentação do modelo** (Transparência / model card) | ❌ | ✅ | ✅ | ✅ |
| Tela de Privacidade | ✅ | ✅ | ✅ | ✅ |
| Swagger (documentação da API) | ✅ (leitura) | ✅ | ✅ | ✅ |
| Banco de dados (acesso direto) | ❌ | ❌ | ❌ | ✅ (só administração e backup) |
| Segredos (`JWT_SECRET`, senha do banco) | ❌ | ❌ | ❌ | ✅ |
| Dados brutos, base tratada e artefatos do modelo | ❌ | ❌ | ❌ | ✅ (Data Steward também) |

As permissões são verificadas **no back-end**, não só na interface:
- **por rota**, no `SecurityConfig`: `/api/users` e `DELETE /api/users/**` só para `ADMIN`;
- **por dono do recurso**, nos *services*.

Quando o recurso é de outra pessoa, a resposta é 404, para não revelar que ele existe.

### 6.2 Controles adotados (implementados)

| Controle | Como |
|---|---|
| **Senhas com hash** | BCrypt; limite de 72 bytes e mínimo de 8 caracteres; a senha nunca é armazenada nem devolvida |
| **Autenticação por token** | JWT assinado com HMAC-SHA, emissor fixo e expiração de 1 h; chave só em variável de ambiente |
| **Sessão sem estado** | O servidor não guarda sessão; o token é validado a cada requisição; conta desativada perde o acesso na hora |
| **Mínimo privilégio** | Todo cadastro novo é operador; só o gestor promove perfis; o gestor não altera o próprio perfil |
| **Não revela usuários** | Login responde "E-mail ou senha inválidos." sem dizer qual dos dois está errado |
| **CORS com lista branca** | Só as origens em `CORS_ALLOWED_ORIGINS` chamam a API pelo navegador |
| **Validação estrita** | Duas camadas (Spring e Python); campos extras e tipos errados são rejeitados |
| **Proteção contra XSS no front** | Todo texto passa por `esc()` antes de entrar no HTML; a sessão fica no `sessionStorage` (some ao fechar a aba) |
| **Registro de predições** | Toda predição grava entrada, saída, versão do modelo, usuário e data/hora; nunca é sobrescrita |
| **Exclusão lógica** | Casos e contas não são apagados fisicamente; o histórico fica para auditoria |
| **Segredos fora do código** | `DB_PASSWORD`, `JWT_SECRET` e `ADMIN_PASSWORD` só em variáveis de ambiente; dados brutos fora do Git |
| **Minimização na tela** | Formulário sem campos de identificação nem texto livre |

### 6.3 Controles propostos (para o uso real)

| Área | Proposta |
|---|---|
| **Criptografia em trânsito** | HTTPS/TLS obrigatório entre navegador, Spring, API Python e banco (hoje a execução local usa HTTP) |
| **Criptografia em repouso** | Disco e backups do PostgreSQL criptografados; colunas `request_data` e `response_data` criptografadas na aplicação (ex.: AES-GCM com chave em cofre de segredos) |
| **Gestão de segredos** | Cofre de segredos (ex.: Vault) em vez de variáveis soltas; rotação periódica da `JWT_SECRET` |
| **Registro de acessos** | Log de autenticação (sucesso e falha), de consultas ao histórico e de alterações de usuário, com usuário, IP, rota e data/hora, guardado por 6 meses (Marco Civil da Internet, art. 15) |
| **Auditoria de operações** | Tabela de auditoria para criação, edição e exclusão de casos e usuários (item 13 do back-end) |
| **Proteção contra força bruta** | Limite de tentativas de login e rate limiting por IP (item 18 do back-end) |
| **DLP (prevenção de vazamento)** | Sem exportação em massa para o operador; exportação do gestor (se criada) registrada e sem `created_at` exato; mascaramento do e-mail dos operadores na auditoria; alerta para consultas anormais (ex.: centenas de predições lidas em minutos); proibição de copiar a base para fora do ambiente interno |
| **Revisão de acessos** | Revisão trimestral de quem tem perfil `ADMIN`; desativação automática de contas sem uso por 90 dias |
| **Sessão no navegador** | Token em cookie `HttpOnly` + `Secure` + `SameSite` com refresh token, no lugar do `sessionStorage` |

---

## 7. Linhagem dos dados (extra)

```mermaid
flowchart TD
    A["Dados abertos PRF<br>acidentes2022…2026_todas_causas_tipos.csv<br>(SHA-256 registrado em metadados.json)"]
    B["02_etl.ipynb<br>extração → 1 linha por pessoa → alvo →<br>seleção → limpeza → generalização → raras"]
    C["data_processed/sinistros_pi_pessoa.parquet<br>14.193 pessoas × 27 colunas<br>+ metadados.json + relatorio_qualidade.csv"]
    D["03_treinamento.ipynb<br>StratifiedGroupKFold por id · 7 modelos + Dummy ·<br>RandomizedSearchCV · limiares fora da amostra"]
    E["models/best_model.joblib — SVC v1.0.0<br>+ metadata.json + operating_config.json<br>+ shap/background.joblib + MODELCARD.md"]
    F["API Python (FastAPI) /predict<br>probabilidade + faixa + SHAP local"]
    G["Backend Spring /api/predict<br>valida, chama a API e grava"]
    H[("PostgreSQL · predictions<br>entrada, saída, model_version,<br>usuário, created_at")]
    A -->|leitura Latin-1, recorte UF=PI| B --> C --> D --> E --> F
    G -->|OpenFeign| F
    G --> H
```

| Etapa | Artefato | Versão / rastreio |
|---|---|---|
| Dado bruto | 5 CSVs anuais da PRF | Hash SHA-256 de cada arquivo em `metadados.json` (`arquivos_origem`) |
| Tratamento | `notebooks/02_etl.ipynb` | Commit do Git (ex.: `c784721`) e data de geração em `metadados.json` (`gerado_em`) |
| Dado tratado | `sinistros_pi_pessoa.parquet` | Regerado pela ETL; período e total de linhas em `metadados.json` |
| Treino | `notebooks/03_treinamento.ipynb` | `random_state=42`; hiperparâmetros em `best_hiperparameters.json` |
| Modelo | `best_model.joblib` | **v1.0.0** (`metadata.json` → `versao_modelo`), model card com a mesma versão |
| Predição | Registro em `predictions` | Coluna `model_version` em cada linha: dá para saber qual modelo gerou cada resultado |

**Regra de versionamento:** qualquer mudança na ETL (regra de limpeza, categorias, generalização) ou novo retreino gera **nova versão do modelo**, atualização do `metadata.json` e do model card, e as predições novas passam a registrar a versão nova. As antigas mantêm a versão com que foram feitas.

---

## 8. Direitos do titular e retenção (extra)

### 8.1 Quem é o titular

Os titulares são:
- **as pessoas envolvidas nos sinistros**, cujos dados geram os casos e as predições;
- **os usuários do sistema** (operadores e gestores), cujos dados de conta ficam guardados.

### 8.2 Revisão de decisão automatizada (LGPD, art. 20)

O sistema **não decide sozinho**: a faixa de risco é apoio, e o operador decide o despacho. Mesmo assim, há revisão humana:

| Item | Definição |
|---|---|
| **Como pedir** | Na tela de Resultado, botão **"Solicitar revisão humana"** (`POST /api/predictions/{id}/review`). O titular que não usa o sistema (pessoa envolvida) pede pelo canal do **encarregado da PRF** (ouvidoria / Fala.BR), informando a ocorrência |
| **Quem analisa** | O **gestor/auditor** (supervisor da central), que vê os pedidos marcados na tela de Auditoria. Pedidos de titulares externos são encaminhados pelo encarregado ao gestor |
| **Prazo** | Até **15 dias** para resposta ao titular (alinhado ao art. 19, II, da LGPD). Pedidos de operadores sobre casos em andamento são analisados no mesmo turno |
| **Como é registrado** | Hoje: `predictions.review_requested_at` (data do pedido), visível ao gestor. **Proposto:** registrar também quem revisou, a data da revisão, a decisão (mantida ou alterada) e a justificativa, sem sobrescrever a predição original |
| **Informações ao titular** | Critérios usados (atributos de entrada), principais fatores da predição (SHAP), versão do modelo e limitações (model card / tela Transparência), respeitado o segredo do modelo (art. 20, §1º) |

### 8.3 Outros direitos (art. 18)

| Direito | Como é atendido |
|---|---|
| Confirmação e acesso | O operador vê o próprio histórico; o titular externo pede ao encarregado, que consulta pela auditoria |
| Correção | O dono do caso pode atualizar a análise (`PUT /api/analyses/{id}`) e rodar nova predição; a anterior continua no histórico |
| Anonimização, bloqueio ou eliminação | Exclusão lógica imediata do caso; eliminação ou anonimização definitiva ao fim da retenção (8.4) |
| Informação sobre compartilhamento | Tela de Privacidade: os dados não são compartilhados fora do órgão |

### 8.4 Política de retenção (proposta para o uso real)

> O protótipo **ainda não executa** esta política: não há rotina de anonimização ou descarte nem registro de acessos.

| Dado | Prazo | Depois do prazo |
|---|---|---|
| Predições e casos (`predictions`, `analyses`) | **2 anos** a partir da criação | Anonimização: remove o vínculo com o usuário e generaliza o `created_at` para mês/ano; ficam só os dados agregados para monitorar o modelo |
| Pedidos de revisão | Mesmo prazo da predição a que se referem | Junto com a predição |
| Contas de usuário | Enquanto ativas; desativadas: **6 meses** | Anonimização de nome e e-mail (mantém só o `id` para não quebrar o histórico) |
| Logs de acesso (proposto) | **6 meses** | Eliminação |
| Base tratada e artefatos do modelo | Enquanto o modelo estiver em uso + 1 versão seguinte | Eliminação da base; o modelo antigo pode ser arquivado para auditoria |
| Dados brutos | Não ficam no sistema (baixados da fonte pública quando necessário) | — |

**Justificativa:**
- **2 anos** cobrem a auditoria das decisões, os pedidos de revisão e o monitoramento do desempenho do modelo ao longo de dois ciclos anuais. Isso evita guardar indefinidamente uma inferência sobre saúde (necessidade e segurança).
- **6 meses** para logs seguem o Marco Civil da Internet (art. 15).

---

*Documento mantido pelo Data Steward. Deve ser atualizado a cada nova versão da ETL ou do modelo.*
