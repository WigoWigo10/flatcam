# Protótipo FUT-01: GEOS nativo via FFM — 20/12/2026

**Conclusão: não integrar.** O GEOS nativo reduziu a alocação, mas o tempo
ficou praticamente igual ao do port Java (−5% num caso, +5% no outro) e a
saída deixou de ser idêntica bit a bit num dos casos. O código continua no
repositório como opção desligada, para servir de árbitro de paridade se
necessário.

## O que foi feito

- [NativeGeos](../../flatcam-cam/src/main/java/org/flatcam/cam/ncc/geosnative/NativeGeos.java)
  chama `GEOSBuffer_r` pela FFM do Java 25. Geometrias vão e voltam em WKB
  (sem perda de precisão), com um contexto GEOS protegido por lock.
- Só é ativado com `-Dflatcam.geos.native=<diretório>` (e
  `--enable-native-access=ALL-UNNAMED`, para não gerar aviso). Sem a
  propriedade, nada nativo é carregado.
- Uso restrito aos dois buffers da máscara do Rest (`core` e `needed` em
  `NccGenerator.clearAreaImpl`), o alvo restante de PERF-01.
- DLLs: GEOS 3.10.3 extraído do wheel Windows do Shapely 1.8.5.post1, a versão
  da referência Python. Nenhum código do pacote foi executado.
- [NativeGeosTest](../../flatcam-cam/src/test/java/org/flatcam/cam/ncc/geosnative/NativeGeosTest.java)
  compara com o port Java; fica desativado sem a propriedade.

## Resultado

Quatro pares alternados por caso, mesmo jar dos dois lados, só a propriedade
muda. O tempo de CPU da thread inclui o tempo gasto dentro do GEOS.

| Caso | CPU Java | CPU nativo | Variação | Alocação Java → nativo | Saída |
|---|---:|---:|---:|---:|---|
| Audio, Rest com três Clear | 17,29 s | 16,36 s | −5% | 7.194 → 4.535 MiB | Difere nas fresas 0,8 e 0,4 mm |
| Breadboard 2×2, Rest Standard | 4,01 s | 4,23 s | **+5%** | 1.637 → 1.227 MiB | Idêntica |

Na Audio, as fresas que passam pela máscara mudam de hash, mas mantêm o mesmo
número de partes e pontos, o comprimento até a 4ª casa decimal, a área
restante e zero falhas. É ruído de ponto flutuante nos recortes pela máscara,
coerente com a concordância de ~1e-14 mm entre o port e o GEOS registrada em
[INVESTIGACAO_CAM.md](INVESTIGACAO_CAM.md).

## Por que não compensa

- O port Java já é rápido nesses buffers. O custo de converter para WKB e de
  volta consome quase todo o ganho do código nativo; na Breadboard, onde as
  máscaras são menores, ele piora o tempo.
- Trocar o kernel exigiria aceitar tolerância numérica no lugar da regra de
  saída idêntica e refazer as referências.
- Somaria DLL por plataforma, cancelamento apenas entre chamadas e um
  toolchain a mais.

## Se for retomado

O ganho de alocação (−25% a −37%) só valeria a pena se a memória passar a
limitar placas grandes (PERF-03). Nesse caso, compensaria mover **sequências**
inteiras de operações para o GEOS, como os buffers mais o recorte dos
caminhos, para converter os dados uma vez só. Converter a cada chamada isolada
não compensa.
