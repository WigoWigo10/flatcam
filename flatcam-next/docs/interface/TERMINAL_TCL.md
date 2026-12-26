# Terminal Tcl — FlatCAM FX

Atualizado em 2026-10-06, sobre `ad943c9b`, branch `flatcam-next`.

Abra **Ferramentas > Linha de Comando Tcl**. `help` lista comandos;
`help open_project`, `help save_project`, `help plot_all`, `help plot_objects`,
`help set_active`, `help offset`, `help scale`, `help mirror`, `help skew` e `help rotate`
mostram sintaxe e referências. O Terminal executa um script por vez no worker,
com Cancelar/ESC. Ele não é um interpretador Tcl completo: os limites de
`TclInterpreter` continuam válidos.

Também há ajuda específica para `join_geometry`/`join_geometries`,
`join_excellon`/`join_excellons`, `export_excellon`/`export_exc`/`ee`,
`export_gerber`/`export_grb`/`egr` e `export_svg`.

## Abertura de projeto

Atualização 2026-10-12: `open_project` recusa alterações não salvas. Salvar
primeiro ou descartar explicitamente com `open_project {arquivo} -force true`
(extensão FX). Force não ignora rascunhos, cancelamento ou validação de carga.
Detalhes: [PROJETO_NAO_SALVO.md](../importacao/PROJETO_NAO_SALVO.md).

```tcl
open_project {C:/pasta com espacos/projeto.fcnproj}
get_names
```

Aceita `.fcnproj` e `.FlatPrj`, inclusive os formatos comprimidos já suportados
pelo menu Arquivo. Use `/` nos caminhos Windows e chaves para nomes com espaços,
evitando substituição/escapes do Tcl. Não há seletor de arquivo nesse comando.

A leitura/decodificação e a análise CNC usam o mesmo carregador do menu, fora
da thread FX. O próximo comando só começa depois da publicação do projeto.
A publicação preserva cores, visibilidade, follow, ferramentas e parâmetros
suportados pelo importador existente. O comando não salva nem modifica o arquivo
original e não atualiza a preferência real de último diretório.

Abrir substitui o projeto atual: salve antes suas alterações em memória.
Rascunhos de editores precisam ser aplicados/cancelados. Uma operação principal
em andamento também bloqueia a abertura. Se a leitura falhar, houver cancelamento
antes da publicação, cores inválidas ou edição/troca do projeto durante a carga,
a publicação é recusada e o projeto corrente fica intacto. Não há rollback geral
para falhas inesperadas durante a publicação FX, como falta de memória.

O carregamento pelo próprio Terminal não cancela o script: é possível usar
`open_project {...}; offset {objeto} -x 2; get_names` na mesma entrada.
Aberturas pelo menu continuam cancelando um script que esteja trabalhando no
projeto anterior. Avisos e limites da importação Python não foram removidos.

Em um projeto vazio, `open_gerber` e `open_excellon` adotam a unidade do
primeiro arquivo. Se já há objetos, as novas importações Gerber/Excellon usam
a unidade do Plot. A conversão inclui aberturas Gerber, posições, rasgos e
diâmetros Excellon. O comando `scale` do Excellon muda as posições dos
furos e os trajetos dos rasgos, mantendo os diâmetros físicos.

## Salvar projeto

```tcl
save_project {C:/pasta com espacos/projeto.fcnproj}
save_project {C:/pasta com espacos/projeto.FlatPrj}
```

O formato é determinado pela extensão explícita, sem seletor de arquivo:
`.fcnproj` = nativo FX, `.FlatPrj` = exportação Python 8.994. Outras extensões
são recusadas para não gravar silenciosamente o formato errado. O destino pode
ser relativo ou absoluto; sua pasta precisa existir. O comando **substitui um
arquivo existente**, assim como o comando Python; use outra cópia para ensaios.

Usa o snapshot/serializadores do menu, incluindo geometria editada, ferramentas,
parâmetros representáveis, cores, follow, visibilidade, G-code e avisos de
importação. Os arquivos Gerber/Excellon e CNC originais não são regravados.
Os limites de persistência de cada formato continuam válidos; preferências
globais, seleção e câmera não passam a ser persistidas por esse comando.
A exportação Python avisa no console inferior sobre compatibilidade limitada;
recusas existentes para unidades mistas/exclusões/sondagem não foram removidas.
Mantenha também uma cópia nativa quando houver recursos exclusivos FX.

Feche/aplique/cancele os editores antes de salvar. Uma operação principal
concorrente também bloqueia a gravação. A serialização/compressão é feita no
worker, para um temporário ao lado do destino. Cancelamento ou mudança dos
objetos/configurações detectada antes da publicação descarta o temporário e
preserva o destino. A verificação de estado ocorre na FX; a substituição do
arquivo ocorre no worker. Não existe transação única entre o estado da UI e
o filesystem nem promessa de abortar uma compressão em curso imediatamente.
Há tentativa de rename atômico, com fallback se não suportado pelo filesystem.

O próximo comando aguarda a gravação. Cancelar um script **depois** da publicação
não desfaz arquivos já salvos. O Terminal não muda a preferência de último
diretório nem marca uma versão posterior da UI como salva.

## Plot e seleção

```tcl
plot_all -plot_status False
plot_objects {copper,holes,route} -plot_status True
set_active route
set_active holes
save_project {C:/pasta/so-as-camadas-escolhidas.fcnproj}
```

- `plot_all` habilita todos por padrão; `-plot_status False` oculta. Aceita
  `-use_thread True|False` como dica de compatibilidade, mas não modifica a
  política de workers/renderização FX. Não força desenho pesado na thread FX.
- `plot_objects` recebe nomes exatos separados por vírgulas; nomes com espaços
  ficam dentro de chaves/aspas. Campos vazios são ignorados e nomes repetidos
  são deduplicados; uma lista sem nomes é recusada. Um nome contendo vírgula
  não pode ser representado nessa sintaxe, como no comando legado.
- Booleans são literais (`True/False`, `1/0`, `yes/no`, `on/off`), sem `eval`.
  Valores desconhecidos são recusados. `-plot_status` sem valor usa True.
- Todos os nomes são validados antes de alterar a visibilidade; nomes ausentes
  ou ambíguos não produzem alteração parcial. CNC Jobs sem prévia compatível
  são recusados explicitamente (inclusive no lote `plot_all`), uma limitação FX.
- CNC Jobs com apenas Cut ou Travel contam somente as subcamadas existentes;
  o checkbox Plot e a visibilidade salva não ficam ativos por uma camada ausente.
  O seletor All/Travel/Cut acompanha comandos de visibilidade sem reaplicar
  o filtro anterior sobre o resultado do comando.
- Camadas e overlays são atualizados em lote; árvore/seleção são atualizadas uma
  vez. O próximo comando espera a atualização do modelo/FX, não todos os quadros
  apresentados na GPU ou a preparação assíncrona do display.
- `set_active` **adiciona** o objeto à seleção, como `ObjectCollection.set_active`
  do Python; não é seleção exclusiva. Expande a categoria recolhida e não torna
  uma camada oculta visível, não muda a câmera e não pede foco para a árvore.
  Feche editores de objetos antes de mudar a seleção pelo Terminal.

## Transformações em memória

Os cinco comandos atualizam o objeto existente, sem criar cópia. Use os nomes
exatos retornados por `get_names`; coloque nomes com espaços entre chaves.
Gerber, Excellon e Geometry são suportados. CNC Jobs são recusados: o G-code
não é reescrito. Feche editores de objetos antes dessas transformações.

| Comando | Exemplo | Referência e convenção |
| --- | --- | --- |
| `offset` | `offset {placa} -x 1.2 -y -0.3` | Deslocamento absoluto; eixo omitido vale 0. Também aceita `offset {placa} 1.2 -0.3`. |
| `scale` | `scale {placa} 2 -origin center` | Centro por padrão; fator posicional uniforme prevalece sobre `-x`/`-y`. |
| `scale` por eixo | `scale {placa} -x 2 -y 1 -origin {(3,4)}` | `origin` = (0,0), `min_bounds` = canto inferior esquerdo, `center` = centro ou ponto x,y. Eixo omitido vale 1. |
| `mirror` | `mirror {placa} -axis X -origin 0,0` | Eixo X reflete Y; eixo Y reflete X. Padrão: Y. |
| `mirror` por caixa | `mirror {placa} -axis Y -box {contorno}` | Usa o centro da caixa da referência; `-box` prevalece sobre `-origin`. |
| `skew` | `skew {placa} -x 10 -y 0` | Graus; canto inferior esquerdo do objeto. Eixo omitido vale 0. |
| `rotate` (extensão FX) | `rotate {placa} 90 -origin center` | Graus positivos = horário, negativos = anti-horário, como a UI Transformations Python. Centro do próprio objeto por padrão. |
| `rotate` com referência | `rotate {placa} -90 -origin {(3,4)}` ou `rotate {placa} 90 -box {contorno}` | `origin`, `center`, `min_bounds` ou x,y; `-box` usa o centro da caixa da referência e prevalece sobre `-origin`. |

Geometria sólida/follow/formas/aberturas do Gerber, posições de furos/slots do
Excellon e caminhos por ferramenta da Geometry acompanham a transformação.
Nome, origem, unidades, cores, visibilidade, perfis/diâmetros e parâmetros CNC
existentes permanecem. Metadados de dimensão das aberturas Gerber continuam
com o limite já existente em `GerberImage.transformed`; não houve um novo port
desses metadados. Esta entrega não acrescenta undo/redo Tcl: transformações
limpam o histórico de Mover para não restaurar snapshots anteriores incompatíveis.

## Junções pelo Terminal

```tcl
join_geometry {geometria unida} {rota 1} {rota 2}
join_excellon {furos unidos} {furos 1} {furos 2}
plot_objects {geometria unida,furos unidos}
```

Aliases legados: `join_geometries` e `join_excellons`. A saída vem primeiro;
as fontes são argumentos separados por espaços, não uma lista com vírgulas.
Use chaves para cada nome com espaços. Pelo menos dois objetos **distintos**,
do tipo solicitado e com as mesmas unidades. Não há flags de fusão/conversão
nestes comandos. Nome de saída ocupado recebe sufixo, que o Terminal retorna.

As fontes permanecem intactas. Os resultados começam **ocultos**, como
`plot=False` nos comandos Python; use `plot_objects` para exibir. Não mudam
seleção/câmera nem abrem arquivo externo. Aparência inicial é a padrão FX,
não uma mistura das cores das fontes. Feche editores e conclua operações
principais antes de juntar. As junções dos menus continuam com seu comportamento
de seleção/fit; não foram alteradas nesta entrega.

- Geometry: preserva os caminhos e perfis de cada ferramenta, sem fundir
  ferramentas de mesmo diâmetro — o comando Python chama `merge` sem
  `fuse_tools=True`. O core FX conserva o split multi-tool; misturar single e
  multi é recusado. Valores por ferramenta e V-Tip são remapeados pela ordem
  de entrada. O default global vem da última fonte; overrides iguais a ele
  não precisam ser armazenados. Não une topologicamente os caminhos.
- Single Geometry: como não há split para representar parâmetros distintos,
  exige configurações CNC idênticas. Converta para multi-tool antes de juntar
  objetos com configurações diferentes.
- Multi Geometry: exige mesmo preprocessor e opções comuns de troca/sondagem,
  avanço rápido, posições/exclusões; não mistura fontes configuradas e não
  configuradas. Perfis sem suporte a parâmetros individuais são recusados
  quando a junção exigiria overrides. Não se escolhe silenciosamente um perfil.
- Excellon: funde diâmetros conforme o core existente, a quatro casas; remapeia
  IDs de furos/slots/defaults e seleção do último trabalho Drilling. Ferramentas
  fundidas com parâmetros diferentes são recusadas, inclusive quando uma tem
  parâmetros explícitos e outra não. Ausência de parâmetros é preservada;
  ferramentas de diâmetros distintos podem ter configurações ausentes. Perfis,
  opções comuns e ordenação Drilling precisam ser compatíveis, e não se mistura
  fonte com e sem perfil Drilling configurado. Se fundir uma ferramenta
  selecionada com outra não selecionada ampliaria os caminhos a usinar, a
  junção é recusada; alinhe a seleção antes de juntar.

As recusas são diferenças deliberadas: os merges Python copiam opções globais
da última fonte e podem aceitar estados que o FX não pode preservar. Referências
locais: `TclCommandJoinGeometry.py`, `TclCommandJoinExcellon.py`,
`GeometryObject.merge` e `ExcellonObject.merge`. Isso não declara paridade
de todos os campos legados. Os serializadores existentes e seus limites
continuam valendo, especialmente para exportação Python de V-Tip e overrides.

Cálculo/composição no worker, publicação FX em lote após validar o snapshot
de objetos/configurações/projeto. Cancelamento antes da publicação não cria
saída; editar/remover/renomear ou trocar configurações/projeto durante o trabalho
descarta o resultado. A validação conservadora inclui objetos não participantes.
Uniões JTS individuais não são interrompidas no meio; não há novo undo Tcl nem
rollback geral para falhas inesperadas durante publicação FX.

## Exportação Excellon

```tcl
export_excellon {furos unidos} {C:/pasta/saida.drl}
export_exc {furos unidos} {C:/pasta/outra-copia.drl}
```

Aliases Python: `export_exc` e `ee`. Exige exatamente nome e arquivo de destino,
sem flags, seletor ou extensão acrescentada automaticamente. Caminhos relativos
ou absolutos são aceitos; a pasta precisa existir. **Substitui arquivo existente**:
escolher o próprio arquivo de entrada também o substitui. Use outra cópia nos testes.
Exporta ferramentas, furos e slots atuais do objeto, incluindo edições e junções,
não os bytes originais nem configurações de usinagem. Não gera G-code de furação
nem salva o projeto; a saída é um arquivo Excellon.

Reutiliza `ExcellonExporter` e o formato lembrado pelo diálogo **Arquivo > Exportar >
Excellon** do FX, sem alterar preferências. Configure nesse diálogo unidades,
precisão, zeros e slots G85/roteados antes de executar o script. Sem configuração
válida: IN, decimal 2:4, LZ, slots roteados. Converte das unidades do objeto para
as do formato; conversão/arredondamento podem perder precisão. Não houve alteração
do algoritmo do writer nem importação das preferências globais do Python.

Feche editores e conclua operações principais antes de exportar. Serialização e
gravação ASCII ocorrem no worker, para temporário ao lado do destino. Origem,
nome, versão/projeto, estado dos editores/operação e formato são revalidados antes
de substituir o destino. Erros, cancelamento ou mudanças detectadas antes da
publicação preservam o arquivo existente; temporários são removidos. Tenta rename
atômico, com fallback quando não suportado. Não muda seleção, visibilidade,
geometria em memória nem preferência de último diretório. O próximo comando
aguarda a gravação.

Cancelamento é cooperativo: serialização e escrita individual não são abortadas
no meio. A checagem FX e o rename no worker não formam transação única; cancelar
depois da publicação não desfaz o arquivo. Não se promete tempo máximo para
objetos arbitrários.

Referências locais: `TclCommandExportExcellon.py`, `app_Main.export_excellon` e
`defaults.py`. Python permite omitir filename, usando a pasta de último salvamento;
FX exige destino explícito como diferença deliberada. Os aliases e finalidade
coincidem, mas não há promessa de saída byte a byte idêntica ao legado.

## Exportações Gerber e SVG

```tcl
export_gerber {cobre} {C:/pasta/copia.gbr}
export_grb {cobre} {C:/pasta/outra-copia.gbr}
egr {cobre} {C:/pasta/terceira-copia.gbr}
export_svg {rota} {C:/pasta/rota.svg}
export_svg {rota} {C:/pasta/rota-grossa.svg} -scale_stroke_factor 0.25
export_svg {rota} {C:/pasta/rota-posicional.svg} 0.25
```

Use o nome exato retornado por `get_names`. Gerber aceita somente um objeto
Gerber; SVG aceita Gerber, Excellon, Geometry ou CNC Job com código compatível
com a prévia FX. Ambos exigem destino explícito, relativo ou absoluto, numa
pasta existente, sem seletor ou extensão automática. **Substituem arquivos
existentes**, inclusive a origem se esse caminho for escolhido; teste com cópias.
Não geram programas de usinagem nem salvam o projeto.

Gerber reutiliza `GerberExporter` e o formato lembrado por **Arquivo > Exportar >
Gerber**. Sem configuração válida: IN, precisão 2:4, supressão de zeros L.
Exporta a geometria atual como regiões resolvidas, com vazios/ilhas; não preserva
macros, identidades de aperturas ou comandos originais. Conversão de unidades e
arredondamento seguem o formato; geometrias incompatíveis ou fora da precisão
representável são recusadas. Não importa preferências globais do Python nem
grava preferências FX.

SVG usa unidades e geometria atuais do objeto. CNC é analisado no worker a partir
do código corrente, mesmo se o objeto estiver oculto ou sem cache de Plot.
Código sem prévia compatível (por exemplo G31/G92) é recusado, não exportado
parcialmente. Travel é desenhado sob Cut, independentemente do filtro do Plot.
O SVG usa os estilos do writer, não as cores/visibilidade atuais da janela:
não é uma captura de tela. O eixo Y fica para cima e o enquadramento considera
o traço e os marcadores de ponto. Coordenadas seguem a precisão de seis casas
do writer existente; não se promete saída byte a byte idêntica ao Python.

`scale_stroke_factor` pode ser posicional **ou** opção, nunca ambos. Um valor
positivo produz largura de traço igual a duas vezes o fator, nas unidades do
objeto; não escala as coordenadas. Zero, valor negativo ou ausência usa largura
automática: 0,02 para formas; menor diâmetro de ferramenta conhecido no parser
CNC, ou 0,02 se indisponível. NaN, infinitos e overflow de largura são recusados.
Os marcadores CNC continuam com o tamanho de ferramenta do estilo FX existente.

Feche/aplique/cancele editores e conclua a operação principal antes de exportar.
Serialização e gravação rodam no worker, usando temporário junto ao destino
(ASCII para Gerber, UTF-8 para SVG). Antes da publicação, revalidam origem,
nome/versão, projeto, editores/operação e, no Gerber, formato. Erros, cancelamento
ou alterações detectadas descartam o temporário e preservam o destino existente.
Não mudam seleção, câmera, visibilidade, dados em memória ou último diretório.
O próximo comando aguarda a gravação; um erro interrompe o restante do script.

Cancelamento é cooperativo, por fases e durante o parser CNC; uma serialização
ou escrita individual não é interrompida no meio. A checagem FX e o rename no
worker não formam transação única. Há tentativa de rename atômico com fallback;
cancelar depois da publicação não desfaz o arquivo. Sem promessa de tempo máximo
para objetos arbitrários. Referências locais: `TclCommandExportGerber.py`,
`TclCommandExportSVG.py`, `app_Main.export_svg` e `camlib.Geometry/CNCJob.export_svg`.
O destino obrigatório é diferença deliberada frente ao fallback de pasta Python.

## Diferenças deliberadas frente ao Python

- Este checkout Python não tem `TclCommandRotate.py` nem comando Tcl `rotate`:
  a referência é `ToolTransform.on_rotate_action`/tooltip da UI, que chama
  `rotate(-num, point)`. O comando é uma extensão FX, não port de um comando
  legado. Opera num objeto nomeado, não no centro da seleção múltipla.
  Ângulos finitos são reduzidos módulo 360 antes do cálculo; múltiplos de 360
  não recalculam nem trocam a versão. Não há `eval` nas referências.
- O Python usa `eval` para alguns pontos; FX só aceita dois números finitos,
  com vírgula e parênteses opcionais. Expressões/código Python são recusados.
- `scale -x`/`-y` não colapsa o eixo omitido a zero. Ele permanece com fator 1;
  fator explicitamente zero é recusado. Fatores negativos são permitidos.
- `mirror` sem `-box`/`-origin` atua em (0,0). No comando Python deste checkout,
  a execução sem ambos acaba sem aplicar transformação.
- Skew exige ângulos estritamente entre -90 e 90 graus, sem singularidades
  de tangente. NaN/infinitos e coordenadas resultantes não finitas são recusados.
- Transformar CNC Job não é permitido aqui, mesmo onde o legado admite offset
  ou scale: atualizar somente a prévia sem reescrever o código seria enganoso.
- O Plot é atualizado após publicar a transformação. O `open_project` Python
  deste checkout solicita `plot=False`; FX restaura a visibilidade do projeto.

## Responsividade e limites

Cálculos rodam no worker, com checagem de cancelamento e de identidade/nome da
origem, referência e projeto antes de publicar. Alterar/remover esses objetos
invalida o resultado atrasado. Transformações de identidade não trocam entradas.

Cancelamento é cooperativo: a decodificação JSON/XZ e uma transformação JTS
individual não são interrompidas no meio. A restauração da árvore e a publicação
do Plot ainda ocorrem na FX em lote. Não se promete tempo máximo/fluidez para
projetos arbitrários. O percentual da abertura é por etapas, com progresso do
parser CNC na fase correspondente; transformações sem fração mensurável exibem
progresso indeterminado, não porcentagem inventada. Cancelar um script não desfaz
comandos já publicados nem restaura o projeto anterior após uma abertura concluída.

## Cobertura e próximos incrementos

### Histórico: abertura e transformações

22 regressões novas em `TclFlatcamCommandsTest` e `TclLiveHostTest`: argumentos,
referências, ajuda, transformação de dados reais de todos os tipos suportados,
configurações/cores, projetos nativo e Python comprimido, script após abrir,
arquivo original intacto, cancelamento, rascunhos, erros, FX responsiva e
descarte de resultados atrasados. Testes usam fixtures próprios, não projetos
privados nem preferências/arquivos originais do usuário. Validação manual com
os projetos densos reais ainda é necessária; não é benchmark Python/FX.

Verificação: `mvnw.cmd -q install`, 1063 registrados, 1051 aprovados,
12 opcionais ignorados, zero falhas/erros, limpeza normal ativa. Probes nativos
`--probe` e `--probe --software` aprovados com as classes recompiladas.

### Incremento: salvar, plot e seleção

23 regressões adicionais: os quatro comandos e ajuda, argumentos/booleans,
round-trip dos dois formatos com os quatro tipos de objetos, continuidade do
script pelo Terminal real, seleção aditiva, nomes ambíguos/ausentes, checkbox
Plot e seletor All/Travel/Cut, CNC com apenas uma subcamada, publicação em lote
com um redesenho, cancelamento e alterações concorrentes antes da publicação,
preservação do destino, limpeza de temporários, formatos/estados inválidos e
worker/FX responsiva. Fixtures próprios, sem alterar projetos privados nem
preferências do usuário.

Verificação deste incremento: `mvnw.cmd -q install`, **1110 registrados,
1098 aprovados, 12 opcionais ignorados**, zero falhas/erros. Probes nativos
`run-native.cmd --probe` (D3D/GTX 1650) e
`target/native/FlatCAMFX.exe --probe --software` aprovados; executável atualizado.
Não houve benchmark de fluidez, teste físico CNC nem nova comparação privada
Python/FX. Validação manual do roteiro com projetos reais continua pendente.

### Incremento: rotação no Terminal FX

Sete regressões adicionais: argumentos/sentido/pivôs e ângulos finitos grandes,
rotação dos dados Gerber completos e de furos/slots/caminhos por ferramenta,
parâmetros e apresentação preservados, G-code original intacto, persistência,
identidades, referência vazia, recusas CNC e cancelamento/alterações concorrentes.
`mvnw.cmd -q install`: **1117 registrados, 1105 aprovados, 12 opcionais ignorados**,
zero falhas/erros. Sem novo benchmark nem validação física CNC.

### Incremento: junções Geometry/Excellon

22 regressões adicionais: dez regras de metadados, dois testes de argumentos,
nove do host/Terminal real e um do mapa imutável de IDs Excellon. Cobrem fusão/
não fusão, ferramentas/V-Tip/parâmetros, conflito de tipos/unidades/nomes,
fontes intactas, resultados ocultos, cancelamento/edições/configurações durante
o cálculo, worker responsivo, ajuda, persistência nativa/Python e scripts
encadeados. O teste de configurações salva/reabre e gera G-code em memória,
verificando profundidades/avanços distintos e seleção Drilling remapeada.

`mvnw.cmd -q install`: **1139 registrados, 1127 aprovados, 12 opcionais ignorados**,
zero falhas/erros. Fixtures próprios e limpeza normal; sem alteração dos
projetos privados/preferências, novo benchmark, oráculo privado Python ou teste
físico CNC. A validação manual com projetos reais permanece pendente.
Executável recompilado: `run-native.cmd --probe` (D3D/GTX 1650) e
`target/native/FlatCAMFX.exe --probe --software` aprovados. Esses probes
verificam inicialização/renderização offscreen, não são benchmark das junções.

### Incremento: exportação Excellon

14 regressões adicionais: aliases/argumentos/ajuda, formato compartilhado e seu
fallback, objeto editado, unidades IN/MM, slots, substituição completa do destino,
cancelamento nas fases, alterações da origem/projeto, editores/operação concorrente,
nomes ausentes/ambíguos e tipos inválidos, pasta ausente/destino diretório,
geometria inválida, temporários limpos, worker responsivo e script real
abrir/juntar/rotacionar/exportar/continuar. Parsing de formatos usa strings de teste;
preferências reais só são lidas, não modificadas para simular mudanças de formato.

`mvnw.cmd -q install`: **1153 registrados, 1141 aprovados, 12 opcionais ignorados**,
zero falhas/erros. Probes D3D/GTX 1650 e software aprovados, executável recompilado.
Fixtures próprios, sem alterar projetos privados/preferências. Comparação manual
com projetos reais Python/FX continua pendente; sem benchmark ou teste físico CNC.

Na entrega Excellon, havia **26 famílias FlatCAM (incluindo a extensão FX de rotação)**,
além de aliases e comandos internos do dialeto/shell. Faltam preferências Tcl,
subtract/panelize, exportações Gerber/SVG e flags CAM avançadas. Próxima fatia
sugerida: Gerber/SVG pelo Terminal, reutilizando os writers existentes.

### Incremento: exportações Gerber/SVG — 2026-10-06

Os dois comandos e aliases acima elevam o Terminal a **28 famílias FlatCAM**,
incluindo a extensão FX `rotate`, além de aliases e comandos internos do dialeto.
Não é paridade Tcl completa: preferências, subtract/panelize e flags CAM avançadas
continuam pendentes.

24 regressões adicionais: argumentos/aliases/ajuda, formato Gerber compartilhado
e fallback, unidades MM/IN, geometria editada, quatro tipos SVG, traços/holes/
marcadores, código CNC corrente/oculto, sondagem recusada, destino intacto após
erros/cancelamento/edições concorrentes, temporários limpos, worker responsivo e
script encadeado no Terminal real. Fixtures próprios, sem alterar projetos privados
ou preferências. Comparação manual Python/FX com projetos reais continua pendente;
não é benchmark de desempenho nem validação física CNC.

`mvnw.cmd -q verify`: **1291 registrados, 1279 aprovados, 12 opcionais ignorados**,
zero falhas/erros, com limpeza TempDir normal. Probes do launcher existente,
com o build atualizado, aprovados em D3D/Intel Arc e software forçado; verificam
renderização offscreen, não a fluidez da exportação de projetos densos.

### Incremento: drillcncjob — 2026-10-17

`drillcncjob {furos} -drillz -1.7 -travelz 2 -feedrate_z 300` gera um CNC Job de
furação a partir de um Excellon (porta de `TclCommandDrillcncjob.py`), pelo mesmo
gerador da ferramenta Drilling, no worker, com cancelamento e publicação validada
(origem/projeto inalterados). Ferramentas em ordem crescente de diâmetro, como o
`generate_from_excellon_by_tool(order='fwd')` do Python; só ferramentas com furos
ou slots entram. `-drilled_dias` seleciona diâmetros (comparados a quatro casas,
ou com `-diatol` em %, como `math.isclose(rel_tol)`); diâmetro inexistente é erro.

Aceita todas as flags do Python: `-dpp`, `-spindlespeed`, `-toolchangez`,
`-toolchangexy`, `-startz`, `-endz`, `-endxy`, `-dwelltime`, `-feedrate_rapid`, `-pp`,
`-opt_type`, `-diatol`, `-muted`, `-outname`. Diferenças deliberadas:

- `-drillz` (negativo), `-travelz` e `-feedrate_z` são obrigatórios: o Python cairia
  nas Preferências globais, que este Terminal não lê. Sem `-endz`, usa `-travelz`.
- Troca de ferramenta somente com `-toolchangez`, como o Python quando a opção é dada;
  sem ela não usa o padrão de Preferências do Python.
- `-pp` aceita o nome do perfil Python (`GRBL_11`, `default`, `Marlin`...) ou o nome
  FX; padrão FX portable. Perfis laser/plotter são recusados pelo gerador.
- `-opt_type B|M|T` aplica a ordem por proximidade do FX dentro de cada ferramenta,
  não OR-Tools/TSP; outros valores são recusados. `-muted` não silencia erros.
- Pontos `x,y`/`(x,y)` sem `eval`.

Regressões: três de argumentos (`TclFlatcamCommandsTest`) e uma com o host real
(`TclLiveHostTest`: ordem por diâmetro no G-code, seleção por diâmetro, diâmetro
inexistente e origem não Excellon recusados). Sem comparação diferencial do G-code
de furação contra o Python (Drilling continua nível C na matriz).

## Scripts (Arquivo > Scripting) — 2026-10-17

- **Novo Script** abre uma aba de editor com o modelo do Python (`new_script_object`).
- **Abrir Script...** abre um ou mais `.FlatScript`/`.tcl`/`.txt` no editor, sem executar;
  reabrir o mesmo arquivo seleciona a aba existente.
- **Executar Script...** lê o arquivo e o executa no Terminal (abre a aba Terminal),
  como `on_filerunscript`. Também na toolbar Shell.
- O editor tem realce Tcl (comentários `#`, `$variáveis`, `-opções`, números, strings,
  chaves/colchetes), **Executar**, **Salvar** e **Salvar como…** (gravação via
  temporário + rename). Fechar uma aba alterada pede confirmação.

Diferenças deliberadas: o texto é executado como **um** script pelo dialeto do FX, com
o worker/cancelamento do Terminal; o Run Code do Python envia linha a linha e trata
uma linha com erro como comando multilinha incompleto — aqui o primeiro erro para a
execução. Script é um arquivo numa aba, não um objeto do projeto: não é salvo dentro
do `.fcnproj`/`.FlatPrj` (no Python é um `ScriptObject`). Quatro regressões FX em
`ScriptingTest` e uma de realce em `CodeSyntaxTest`.

### Incremento: PAR-01, primitivas, abertura de arquivos, panelize, fresagem de furos e Paint, 2026-12-25

Onze famílias FlatCAM a mais, conferidas contra os `TclCommand*.py` de referência:

| Comando (aliases) | Flags | Diferença em relação ao Python |
|---|---|---|
| `add_circle nome cx cy r` | — | Círculo com 64 passos (`geometry_circle_steps`); raio ≤ 0 é recusado. |
| `add_rectangle nome x0 y0 x1 y1` | — | Igual. |
| `add_polygon` (`add_poly`) / `add_polyline` | pares x y | Coordenadas ímpares, forma vazia ou inválida são recusadas em vez de virar `fail`. |
| `open_svg` (`import_svg`), `open_dxf` | `-type geometry\|gerber`, `-outname` | Nome padrão é o nome do arquivo. Gerber sem forma fechada é recusado. |
| `open_gcode` | `-outname` | Cria o CNC Job com a prévia do percurso. |
| `panelize` (`pan`, `panel`) | `-columns -rows -spacing_columns -spacing_rows -box -outname` | O eixo omitido vale 1, porque no Python valia 0 e gerava objeto vazio. O espaçamento aceita decimais, porque o Python truncava com `int()`. `-use_thread` é aceito e ignorado. |
| `milldrills` (`milld`), `millslots` (`mills`) | `-milled_dias lista\|all -diatol -tooldia -outname` | Mesma mensagem do Python para diâmetro inexistente. O diâmetro padrão vem da Milling Tool. |
| `paint` | `-tooldia -overlap -order no\|fwd\|rev -offset -method -connect -contour -all -single x,y -box -outname` | O padrão de cada opção omitida vem das preferências do Paint. `laser_lines` é recusado, porque exige aperturas Gerber. `-box` pinta só a parte da origem dentro do objeto de referência. As ferramentas saem como C1, igual ao Python. |

Testes: unidade em `TclFlatcamCommandsTest`. Sessão real em `TclLiveHostTest` com primitivas, arquivos SVG/DXF/G-code, painel 3×2, furos com tolerância e as três áreas do Paint.

Ainda faltam, entre outros: `new_excellon`/`new_gerber`, `export_dxf`, `geo_cutout`, `follow`, `interiors`/`exteriors`, `subtract`, `nregions`, `set_origin` e as consultas e alterações do sistema (`get_sys`, `set_sys`, `list_sys`).

### Incremento: Tools Database no Tcl (`-tooldb`) — 2026-12-26

Extensão do FX, sem equivalente no Tcl do FlatCAM Python (nenhum comando de
`tclCommands/` lê a base). `cncjob` e `drillcncjob` aceitam `-tooldb <nome>`:
as opções não informadas vêm da entrada da Tools Database com esse nome.

- `cncjob`: fresa (alvo Milling) → `-dia`, `-z_cut`, `-z_move`, `-feedrate`,
  `-feedrate_z`, `-feedrate_rapid`. Com `-tooldb`, essas opções deixam de ser
  obrigatórias.
- `drillcncjob`: broca (alvo Drilling) → `-drillz`, `-travelz`, `-feedrate_z`,
  `-dpp` (se a broca usa Multi-Depth), `-spindlespeed` e `-dwelltime` (se usa dwell).
- `-dbpath <arquivo>` escolhe a base; sem ele vale a última base aberta na
  interface. O Terminal nunca abre diálogo.
- Opções informadas têm prioridade. Nome inexistente, repetido ou de outro tipo
  de ferramenta é erro, sem escolher outra entrada.
- Como na interface, a base não é convertida para as unidades do objeto.
  Perfil de pós-processador, troca e demais campos da base não são aplicados
  pelo `cncjob`, que não expõe essas opções.
