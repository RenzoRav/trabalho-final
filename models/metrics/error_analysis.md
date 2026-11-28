# Análise de erros

Falso negativo pode atrasar atendimento grave; falso positivo pode consumir recursos.

      atributo                 categoria  registros  casos_graves  falsos_negativos  taxa_falso_negativo  falsos_positivos  taxa_falso_positivo
  tipo_veiculo                    Ônibus        147            24                24             1.000000                 4             0.032520
  tipo_veiculo               Caminhonete        280            23                18             0.782609                18             0.070039
 tipo_acidente        Colisão com objeto        181            69                38             0.550725                37             0.330357
  tipo_veiculo                 Automóvel        879            74                33             0.445946               168             0.208696
tipo_envolvido                Passageiro        713           145                50             0.344828               222             0.390845
 tipo_acidente                Tombamento         99            25                 7             0.280000                48             0.648649
  faixa_etaria                      0-17        117            30                 8             0.266667                43             0.494253
 tipo_acidente Saída de leito carroçável        208            49                13             0.265306                87             0.547170
      fase_dia                 Amanhecer        146            56                12             0.214286                36             0.400000
  faixa_etaria                     30-44       1046           231                45             0.194805               289             0.354601

Detalhes completos em `error_analysis.csv`.
