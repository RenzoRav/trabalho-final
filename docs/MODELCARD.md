---
language: pt
library_name: scikit-learn
pipeline_tag: tabular-classification
tags:
  - scikit-learn
  - svc
  - tabular-classification
  - road-safety
  - explainability
  - shap
metrics:
  - f2
  - recall
  - precision
  - roc-auc
  - average-precision
model-index:
  - name: svc-prf-piaui-1.0.0
    results:
      - task:
          type: tabular-classification
          name: Predição de lesões graves ou óbito
        dataset:
          type: custom
          name: Sinistros PRF — Piauí, teste reservado
        metrics:
          - type: f2
            value: 0.7031
            name: F2 da classe grave
          - type: recall
            value: 0.8536
            name: Recall da classe grave
          - type: precision
            value: 0.4124
            name: Precisão da classe grave
          - type: roc-auc
            value: 0.8184
            name: ROC-AUC
          - type: average-precision
            value: 0.5877
            name: PR-AUC
---

# Model Card — SVC PRF Piauí 1.0.0

## Detalhes do modelo

### Descrição

Modelo de classificação binária para apoiar a triagem de sinistros de trânsito no Piauí. Estima a probabilidade de uma pessoa envolvida apresentar **lesões graves ou óbito** e converte essa probabilidade em faixas de risco baixo, médio e alto.

- **Versão:** 1.0.0
- **Data:** 2026-11-28
- **Tipo:** Support Vector Classifier com kernel RBF
- **Biblioteca:** scikit-learn
- **Artefato:** `models/best_model.joblib`
- **Tamanho do artefato:** aproximadamente 4,54 MB
- **Entrada:** 24 atributos tabulares produzidos pela ETL
- **Saída:** probabilidade, classe predita, faixa de risco e explicação SHAP local
- **Idioma da documentação e da API:** português

### Fontes do modelo

- Dados Abertos da Polícia Rodoviária Federal, sinistros agrupados por pessoa.
- Implementação de treinamento: `notebooks/03_treinamento.ipynb`.
- Implementação de inferência: `api-accident-severity/app.py`.

## Usos

### Uso direto

Apoiar a central da PRF na priorização de sinistros e na organização do despacho de recursos. As faixas de risco devem ser interpretadas por profissionais como informação adicional, e não como diagnóstico ou decisão final.

### Uso downstream

O modelo pode ser integrado a painéis e sistemas internos de triagem por meio da API. Uma nova aplicação deve preservar os limiares, as explicações locais, o monitoramento e a revisão humana.

### Usos fora do escopo

O modelo não deve ser usado para:

- negar ou atrasar atendimento;
- substituir avaliação médica, policial ou operacional;
- determinar culpa ou responsabilidade pelo sinistro;
- investigar criminalidade ou aplicar punições;
- precificar seguros ou avaliar indivíduos;
- realizar decisões totalmente automáticas;
- generalizar para outros estados ou períodos sem nova validação.

## Vieses, riscos e limitações

Os dados históricos podem conter subnotificação, inconsistências de preenchimento e vieses decorrentes das práticas operacionais. O recorte contém apenas sinistros do Piauí entre janeiro de 2022 e outubro de 2026.

A análise do teste encontrou concentrações relevantes de falsos negativos:

- **Ônibus:** 100,0% entre 24 casos graves;
- **Caminhonete:** 78,3% entre 23 casos graves;
- **Colisão com objeto:** 55,1% entre 69 casos graves.

Esses grupos têm amostras limitadas e exigem investigação antes de qualquer interpretação causal. A precisão de 41,24% também indica volume elevado de falsos positivos: 822 registros no teste. O arquivo `models/metrics/error_analysis.csv` mostra forte concentração desse erro em bicicletas (22 falsos positivos, taxa de 100% entre os não graves do grupo), pedestres/sem veículo (17, taxa de 100%), motocicletas (464, taxa de 99,36%) e motonetas (62, taxa de 95,38%). Essas taxas indicam que quase todos os registros não graves desses grupos foram classificados como graves no limiar operacional.

O limiar escolhido prioriza recall para reduzir casos graves não identificados, mas aumenta a possibilidade de despacho desnecessário de recursos e pode produzir alertas excessivos justamente em grupos vulneráveis. As taxas por categoria devem ser consideradas junto com o tamanho das amostras e revisadas antes do uso operacional.

Contribuições SHAP representam associações aprendidas pelo modelo, não relações causais. A probabilidade pode perder calibração quando a população ou o processo operacional mudar.

### Recomendações

- Manter revisão humana para todas as faixas de risco.
- Não negar prioridade apenas porque uma predição foi classificada como baixo risco.
- Monitorar falsos negativos, falsos positivos, calibração e desempenho por categoria.
- Revisar especialmente os grupos com maiores taxas de erro.
- Recalibrar probabilidades e limiares antes de mudanças de população ou de uso.
- Atualizar a versão do modelo e este documento conjuntamente.

## Como começar

Instalar as dependências e iniciar a API a partir da raiz do projeto:

```bash
pip install -r requirements.txt
uvicorn app:app --app-dir api-accident-severity --reload
```

Principais endpoints:

- `POST /predict`: probabilidade, classe, risco e explicação local;
- `GET /health`: estado e versão do modelo;
- `GET /model`: metadados e configuração operacional;
- `GET /model-card`: este documento.

O esquema completo da entrada está em `api-accident-severity/schemas.py`. A ordem das colunas é ajustada pela API usando `model.feature_names_in_`.

## Detalhes de treinamento

### Dados de treinamento

- **Total após ETL:** 14.193 pessoas;
- **Treino:** 11.355 registros;
- **Teste reservado:** 2.838 registros;
- **Prevalência da classe grave:** 23,84%;
- **Recorte geográfico:** Piauí;
- **Período:** 2022-01-01 a 2026-10-31.

O alvo `grave_ou_obito` vale 1 para lesões graves ou óbito e 0 para ileso ou lesões leves. Registros sem desfecho conhecido foram removidos.

Foram excluídas colunas que revelam o alvo, como `estado_fisico`, `feridos_graves`, `mortos` e `classificacao_acidente`; colunas indisponíveis no momento do despacho, como `causa_acidente`; e atributos com risco de identificação ou sem utilidade operacional. A lista e as justificativas estão em `notebooks/01_eda.ipynb`.

#### Pré-processamento

O artefato contém um único `Pipeline` com `ColumnTransformer` e classificador:

- numéricos: imputação pela mediana, indicador de ausência e padronização;
- nominais: imputação por categoria desconhecida e one-hot encoding;
- faixa etária: imputação e codificação ordinal;
- indicadores de traçado: passagem direta;
- classes: ponderação `balanced` no SVC.

O modelo recebe as 24 features produzidas pela ETL, não o CSV bruto da PRF.

### Procedimento de treinamento

A separação entre treino e teste e a validação cruzada utilizam `StratifiedGroupKFold` com cinco folds e `id` do sinistro como grupo. Pessoas do mesmo sinistro não aparecem nos dois lados de uma divisão.

Foram comparados um `DummyClassifier` estratificado e sete algoritmos. Cada algoritmo foi avaliado com parâmetros padrão e com `RandomizedSearchCV`, usando até 20 combinações. A seleção utilizou o **F2 da classe grave**, que atribui maior importância ao recall porque o falso negativo foi considerado o erro mais custoso.

O teste não participou do treinamento, da busca de hiperparâmetros, da seleção do modelo nem da definição dos limiares.

#### Hiperparâmetros do modelo selecionado

| Hiperparâmetro | Valor |
| --- | --- |
| `kernel` | `rbf` |
| `C` | `1` |
| `gamma` | `scale` |
| `class_weight` | `balanced` |
| `probability` | `True` |
| `random_state` | `42` |

O ganho de validação cruzada sobre o SVC com parâmetros padrão foi **+0,2972 F2**. A busca do SVC otimizado levou aproximadamente 620 segundos.

## Panorama da comparação de modelos

Os resultados abaixo vêm de `models/model_comparison.csv` e representam **validação cruzada no treino**, não o teste reservado. O Dummy aparece apenas com seus parâmetros padrão.

| Modelo | F2 padrão | F2 otimizado | Ganho | Recall otimizado | ROC-AUC | PR-AUC |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Dummy | 0,2503 | — | — | — | — | — |
| Árvore | 0,4648 | 0,6820 | +0,2172 | 0,7877 | 0,8046 | 0,5349 |
| Random Forest | 0,4194 | 0,6912 | +0,2718 | 0,7858 | 0,8228 | 0,5916 |
| KNN | 0,3752 | 0,4073 | +0,0321 | 0,3926 | 0,6948 | 0,4145 |
| Regressão Logística | 0,4383 | 0,6885 | +0,2502 | 0,7777 | **0,8313** | **0,6057** |
| MLP | 0,4645 | 0,4796 | +0,0151 | 0,4579 | 0,8251 | 0,5917 |
| Naive Bayes | 0,5156 | 0,5404 | +0,0248 | 0,5712 | 0,7513 | 0,4681 |
| **SVC** | 0,3980 | **0,6952** | **+0,2972** | **0,7954** | 0,8203 | 0,5577 |

Todos os modelos otimizados superaram o baseline em F2. O SVC obteve o maior F2 e o maior ganho sobre sua configuração padrão, superando o baseline em 0,4449 de F2. O Random Forest ficou muito próximo, com 0,6912.

A Regressão Logística apresentou os melhores ROC-AUC e PR-AUC, mas não o maior F2 no limiar padrão de classificação. Isso mostra que a escolha depende do objetivo operacional: o projeto priorizou identificar casos graves usando F2, em vez de selecionar apenas pela melhor ordenação das probabilidades.

![Comparação do F2 entre modelos com parâmetros padrão e otimizados](../models/metrics/metrics_comparison.png)

## Avaliação

### Dados, fatores e métricas

A avaliação final foi realizada uma única vez no conjunto reservado de 2.838 pessoas: 2.162 casos da classe 0 e 676 da classe 1.

Além das métricas agregadas, os erros foram analisados por tipo de veículo, tipo de envolvido, tipo de acidente, fase do dia e faixa etária. Categorias com menos de 20 registros não receberam interpretação individual.

- **F2:** média ponderada que favorece recall sobre precisão;
- **Recall da classe grave:** proporção de casos graves identificados;
- **Precisão da classe grave:** proporção de alertas graves que estavam corretos;
- **ROC-AUC e PR-AUC:** capacidade de ordenação das probabilidades.

### Resultados

| Métrica | Valor |
| --- | ---: |
| F2 da classe grave | 0,7031 |
| Recall da classe grave | 0,8536 |
| Precisão da classe grave | 0,4124 |
| F1-macro | 0,6502 |
| Acurácia | 0,6755 |
| ROC-AUC | 0,8184 |
| PR-AUC | 0,5877 |

| Resultado | Quantidade |
| --- | ---: |
| Verdadeiros negativos | 1.340 |
| Falsos positivos | 822 |
| Falsos negativos | 99 |
| Verdadeiros positivos | 577 |

![Matriz de confusão absoluta e normalizada do SVC no teste](../models/metrics/confusion_matrices.png)

![Curvas ROC e Precision–Recall do SVC no teste](../models/metrics/roc_precision_recall_curves.png)

O relatório em `models/metrics/classification_reports.txt` detalha o comportamento por classe:

| Classe | Precisão | Recall | F1 | Suporte |
| --- | ---: | ---: | ---: | ---: |
| Não grave | 0,93 | 0,62 | 0,74 | 2.162 |
| Grave ou óbito | 0,41 | 0,85 | 0,56 | 676 |
| Média macro | 0,67 | 0,74 | 0,65 | 2.838 |
| Média ponderada | 0,81 | 0,68 | 0,70 | 2.838 |

Assim, o recall elevado da classe grave é acompanhado por recall de apenas 62% para a classe não grave. A acurácia isolada não representa adequadamente esse trade-off.

![Classification report do SVC por classe no teste](../models/metrics/classification_reports.png)

### Limiares operacionais

Os limiares foram definidos com previsões fora da amostra do treino. O limiar de triagem busca 95% de recall e o limiar alto maximiza o F2.

| Faixa | Regra |
| --- | --- |
| Baixo | probabilidade < 0,0615 |
| Médio | 0,0615 ≤ probabilidade < 0,1224 |
| Alto | probabilidade ≥ 0,1224 |

A classe `grave_ou_obito` é predita quando a probabilidade atinge o limiar alto.

![Seleção dos limiares usando F2, recall e precisão nas previsões fora da amostra](../models/metrics/threshold_selection.png)

## Explicabilidade e análise do modelo

A importância global e as explicações locais utilizam SHAP. Para o SVC, a API aplica `PermutationSHAP` sobre os atributos transformados e agrega as contribuições aos atributos originais da ETL.

Principais atributos por importância global média absoluta:

| Atributo | Participação |
| --- | ---: |
| `tipo_veiculo` | 47,91% |
| `tipo_acidente` | 10,88% |
| `idade_veiculo` | 9,57% |
| `br` | 4,31% |
| `dia_semana` | 3,70% |

Cada resposta de `/predict` inclui os cinco fatores com maior contribuição absoluta e informa se eles aumentam ou reduzem a probabilidade. Os artefatos estão em `models/shap/`.

## Especificações técnicas

### Objetivo e arquitetura

Classificação binária supervisionada por SVC com kernel RBF, precedida por imputação, codificação e padronização no mesmo pipeline serializado.

### Software

As dependências do projeto estão em `requirements.txt`. O artefato `joblib` deve ser carregado em ambiente com versões compatíveis de Python, scikit-learn, NumPy e SHAP.

### Artefatos relacionados

- `models/metadata.json`: versão, métricas e configuração;
- `models/operating_config.json`: limiares operacionais;
- `models/model_comparison.csv`: baseline e ganho da otimização;
- `models/metrics/final_evaluation.json`: avaliação final;
- `models/metrics/classification_reports.txt`: métricas detalhadas por classe;
- `models/metrics/error_analysis.csv`: erros por categoria;
- `models/metrics/test_predictions.csv`: predições, probabilidades, riscos e tipos de erro;
- `models/metrics/metrics_comparison.png`: comparação entre modelos e ganhos;
- `models/metrics/confusion_matrices.png`: matriz de confusão absoluta e normalizada;
- `models/metrics/roc_precision_recall_curves.png`: curvas ROC e Precision–Recall;
- `models/metrics/threshold_selection.png`: relação entre limiares, F2, recall e precisão;
- `models/shap/shap_feature_importance.csv`: importância global.

## Autores e contato

- **Autores do model card:** equipe do trabalho final.
- **Manutenção:** responsáveis pelo repositório do projeto.
- **Contato:** utilizar o canal de comunicação definido pela equipe no repositório.
