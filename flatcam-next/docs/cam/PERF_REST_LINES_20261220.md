# Otimização dos gargalos Rest e Lines — 20/12/2026

Continuação de [GEOMETRY_HOTSPOTS_20261118.md](GEOMETRY_HOTSPOTS_20261118.md),
que localizou os gargalos sem alterar o algoritmo. Esta etapa altera dois
pontos e exige **saída idêntica**: o mesmo SHA-256 dos caminhos de cada fresa,
da geometria final e da área de limpeza, nos quatro casos da medição original.

## Resultado

| Caso | Antes | Depois | Variação | Alocação antes → depois |
|---|---:|---:|---:|---:|
| Horizon Choc, Lines, 0,4 mm | 5,81 s | 4,38 s | **−25%** | 1.662 → 1.469 MiB |
| Horizon 2×2, Lines, 0,4 mm ¹ | 20,3 s | 14,4 s | **≈ −29%** | 5.876 → 5.175 MiB |
| Audio, Rest com três Clear (Lines) | 19,73 s | 17,98 s | **−9%** | 7.553 → 7.197 MiB |
| Breadboard 2×2, Rest com três Clear (Standard) | 4,28 s | 4,14 s | −3% | 1.636 → 1.638 MiB |

Mediana do tempo de CPU da thread de geração em quatro pares alternados
(referência, nova, referência, nova...), uma JVM nova por amostra.
¹ Horizon 2×2: tempo de parede, mediana de três execuções seguidas de cada
versão, sem alternância.

Os hashes coincidiram com a referência em **todas** as execuções, inclusive as
alternadas. Não houve mudança de caminhos, ordem, direção, contagem de falhas
nem área restante.

**PERF-02 (Lines)** teve o ganho esperado. **PERF-01 (Rest)** teve um ganho
pequeno: removeu as cópias de lista identificadas no perfil, mas os dois
buffers da máscara continuam dominando o tempo. Reduzir esse custo exige mexer
no próprio buffer (ou reaproveitar resultados entre fresas), o que não foi
feito.

## O que mudou

### Lines: recorte por linha de varredura

`line.intersection(safeArea)` usa o overlay clássico do JTS 1.20, que monta o
grafo topológico de toda a área segura a cada linha, com todos os furos de
pads. [ScanLineClipper](../../flatcam-cam/src/main/java/org/flatcam/cam/ncc/ScanLineClipper.java)
passa ao mesmo `Geometry.intersection` só os componentes e furos cujo envelope
toca a linha, mantendo a ordem original deles.

Por que o resultado não muda: anéis que não tocam a linha não criam nós de
interseção e não alteram a localização de nenhum ponto dela. As arestas da
linha entram primeiro no grafo, então a ordem e a direção dos trechos
continuam as mesmas. O teste de envelope é inclusivo: anéis tangentes ou com
arestas colineares à linha são mantidos.

Teste: [ScanLineClipperTest](../../flatcam-cam/src/test/java/org/flatcam/cam/ncc/ScanLineClipperTest.java)
compara o WKT com `intersection` em linhas e colunas, incluindo arestas
colineares, multipolígono, 120 pads erodidos e linha fora da área.

### Rest: menor segmento atingido no buffer

`GeosSubgraphDepthLocater.getDepth` acumulava todos os segmentos atingidos
numa lista para depois chamar `Collections.min`. A varredura agora faz as
mesmas comparações (`next.compareTo(candidato) < 0`), na mesma ordem, e só
copia o segmento quando ele vira o candidato. Empates e comparações não
transitivas continuam com o mesmo resultado do `Collections.min`.

## Método

- Referência: as classes CAM da revisão `aa68ff32`, congeladas num jar antes
  da mudança. Versão nova: o mesmo módulo com as duas alterações.
- Probe: `tools/ConnectMeasurementProbe.java`, com Connect ligado e os mesmos
  quatro casos e parâmetros de `tools/measure_connect.py`.
- Corpus: `python tools/download_community_boards.py` e
  `CommunityBoardInventory` (88 arquivos, nenhum erro).
- Windows 11, Oracle Java 25.0.4.1, `-Xmx4g`, sem JFR nem agente.
- As primeiras medições, feitas em sequência e não alternadas, variaram até
  ±40% por carga da máquina; uma delas foi feita com a suíte de testes rodando
  em paralelo. Só as medianas alternadas acima são usadas como resultado.

## Limites

- Quatro casos de duas placas públicas. Outras placas podem ter proporções
  diferentes entre furos e área.
- Não foi medido o efeito sobre o pico de memória residente, só a alocação
  acumulada da thread.
- Os alvos restantes de PERF-01 continuam: buffers da máscara (`core` e
  `needed`) e o recorte dos caminhos pela máscara.
