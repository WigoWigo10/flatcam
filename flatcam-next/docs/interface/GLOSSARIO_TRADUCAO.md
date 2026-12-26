# Glossário de tradução da interface

Proposta de 20/12/2026 para a regra **A** da
[auditoria visual](AUDITORIA_VISUAL_20261220.md): todo texto exibido é
traduzido, e o nome original em inglês aparece no tooltip. Ainda não foi
aplicado ao código.

## Regras

1. **Rótulo traduzido, original no tooltip.** O tooltip começa com o nome em
   inglês entre parênteses, por exemplo: *(Feedrate Z) Velocidade de descida
   do eixo Z durante o corte.*
2. **Um termo, uma tradução.** Mesmo termo, mesma palavra, em todos os painéis.
   As variantes da coluna "Substitui" deixam de ser usadas.
3. **Não traduzir:** nomes de formato e de objeto (Gerber, Excellon, Geometry,
   CNC Job, G-code, SVG, DXF, FlatPrj), nomes das ferramentas no menu (NCC,
   Paint, Cutout, Isolation, Drilling, Panelize, Solder Paste, Rules Check),
   "Plot Area", nomes de perfis de pós-processador, comandos Tcl, chaves salvas
   em projetos e na Tools Database, e todo texto que vai para o G-code.
4. **Unidades em minúsculas:** mm, in, mm/min, in/min, s, RPM, %.
5. **Valores de combos** são traduzidos só na exibição. O valor salvo continua
   o canônico (CLIMB, AROUND...).

A coluna Python registra a tradução pt-BR do FlatCAM legado, como referência.
As colunas ES e FR são propostas e precisam da revisão nativa do UX-03.

## Alturas e profundidades (Z)

| Original | pt-BR | Python pt-BR | Substitui | ES | FR |
|---|---|---|---|---|---|
| Cut Z | Profundidade de corte | Profundidade de Corte | — | Profundidad de corte | Profondeur de coupe |
| Multi-Depth | Várias passadas | Multi-Profundidade | — | Varias pasadas | Passes multiples |
| Depth / Pass | Profundidade por passada | Profundidade por Passe | "por passe" | Profundidad por pasada | Profondeur par passe |
| Travel Z | Altura de deslocamento | Altura do Deslocamento | "Z de deslocamento" | Altura de desplazamiento | Hauteur de déplacement |
| Start Z | Altura inicial | — | — | Altura inicial | Hauteur initiale |
| End Z | Altura final | — | — | Altura final | Hauteur finale |
| End move Z | Altura do movimento final | — | — | Altura del movimiento final | Hauteur du mouvement final |
| Tool change Z | Altura de troca de ferramenta | — | "Z de troca de ferramenta" | Altura de cambio de herramienta | Hauteur de changement d'outil |
| Over Z | Altura de passagem | Sobre Z | — | Altura de paso | Hauteur de survol |
| Offset Z | Compensação Z | — | — | Compensación Z | Décalage Z |
| Thin Depth | Profundidade das pontes finas | — | — | Profundidad de puentes finos | Profondeur des ponts fins |

## Avanços, rotação e tempo

| Original | pt-BR | Python pt-BR | Substitui | ES | FR |
|---|---|---|---|---|---|
| Feedrate XY / Feed rate | Avanço XY | Taxa de Avanço XY | "Velocidade de avanço" | Avance XY | Avance XY |
| Feedrate Z | Avanço Z | Taxa de Avanço Z | — | Avance Z | Avance Z |
| Feedrate Rapids / Feed rapids | Avanço rápido | — | — | Avance rápido | Avance rapide |
| Probe feed | Avanço da sonda | — | — | Avance de la sonda | Avance de palpage |
| Spindle RPM | Rotação do spindle (RPM) | Velocidade do Spindle | "Spindle" isolado | Velocidad del husillo (RPM) | Vitesse de broche (RPM) |
| Dwell | Pausa | Esperar Velocidade (incorreto) | — | Pausa | Temporisation |
| Dwell Time | Tempo de pausa | Tempo de Espera | — | Tiempo de pausa | Durée de temporisation |

## Ferramenta

| Original | pt-BR | Python pt-BR | Substitui | ES | FR |
|---|---|---|---|---|---|
| Tool Dia / Diameter | Diâmetro | Diâmetro | — | Diámetro | Diamètre |
| Dia (coluna estreita) | Ø | — | "Dia" | Ø | Ø |
| V-Tip Dia | Diâmetro da ponta V | — | — | Diámetro de la punta V | Diamètre de pointe V |
| Tip Angle | Ângulo da ponta | — | — | Ángulo de la punta | Angle de pointe |
| TT (Tool Type) | Tipo | — | "TT" | Tipo | Type |
| Tool change | Troca de ferramenta | — | — | Cambio de herramienta | Changement d'outil |
| Tool Offset | Compensação da ferramenta | — | — | Compensación de herramienta | Compensation d'outil |
| Custom Offset | Compensação personalizada | — | — | Compensación personalizada | Compensation personnalisée |
| Reset Tool | Restaurar ferramenta | — | — | Restablecer herramienta | Réinitialiser l'outil |
| Preprocessor | Pós-processador | Pré-processador | "Pré-processador" | Posprocesador | Post-processeur |

"Pós-processador" é o termo usual em CAM em português. O nome técnico
*preprocessor* do FlatCAM vai para o tooltip.

## Estratégia de usinagem

| Original | pt-BR | Python pt-BR | Substitui | ES | FR |
|---|---|---|---|---|---|
| Passes | Passadas | Passes | "passes", "passe(s)" | Pasadas | Passes |
| Overlap (%) | Sobreposição (%) | Sobreposição | — | Superposición (%) | Recouvrement (%) |
| Milling Type | Sentido de fresamento | Tipo de Fresamento | — | Sentido de fresado | Sens de fraisage |
| Climb | Concordante | Subida (incorreto) | — | Concordante | En avalant |
| Conventional | Convencional | Convencional | — | Convencional | En opposition |
| Both | Ambos | Ambos | — | Ambos | Les deux |
| Isolation Type | Tipo de isolação | — | — | Tipo de aislamiento | Type d'isolation |
| Ext / Int / Full | Externa / Interna / Completa | — | — | Exterior / Interior / Completo | Extérieure / Intérieure / Complète |
| Follow | Seguir a trilha | Seguir | — | Seguir la pista | Suivre la piste |
| Method | Método | Método | "Metodo" (sem acento) | Método | Méthode |
| Standard / Seed / Lines / Combo | Padrão / Semente / Linhas / Combinado | Padrão / Semente / Linhas | — | Estándar / Semilla / Líneas / Combinado | Standard / Germe / Lignes / Combiné |
| Contour | Contorno | Contorno | — | Contorno | Contour |
| Connect | Conectar | Conectar | — | Conectar | Relier |
| Rest Machining | Usinagem do restante | — | — | Mecanizado del resto | Usinage du reste |
| Forced Rest | Restante forçado | — | — | Resto forzado | Reste forcé |
| Extra Cut | Corte extra | — | — | Corte extra | Coupe supplémentaire |
| Rough / Finish | Desbaste / Acabamento | — | — | Desbaste / Acabado | Ébauche / Finition |
| Path / In / Out (compensação) | Na linha / Por dentro / Por fora | — | "Path" | Sobre la línea / Por dentro / Por fuera | Sur la ligne / Intérieur / Extérieur |

## Cutout e exclusões

| Original | pt-BR | Python pt-BR | Substitui | ES | FR |
|---|---|---|---|---|---|
| Gaps | Pontes | — | "gaps" | Puentes | Ponts |
| Gap size | Largura da ponte | — | — | Ancho del puente | Largeur du pont |
| M-Bites (mouse bites) | Mouse bites | — | — | Mouse bites | Mouse bites |
| M-Bites dia / spacing | Diâmetro / espaçamento dos furos | — | — | Diámetro / separación de los agujeros | Diamètre / espacement des trous |
| Strategy | Estratégia | Estratégia | — | Estrategia | Stratégie |
| AROUND | Contornar | — | — | Rodear | Contourner |
| OVER | Passar por cima | — | — | Pasar por encima | Survoler |
| Margin | Margem | Margem | — | Margen | Marge |

"Mouse bites" fica em inglês: é o nome usado pelos fabricantes de PCB.

## Tools Database e furação

| Original | pt-BR | Python pt-BR | Substitui | ES | FR |
|---|---|---|---|---|---|
| Operation | Operação | Operação | — | Operación | Opération |
| General | Geral | Geral | — | General | Général |
| Drill Slots | Fresar rasgos | — | — | Fresar ranuras | Fraiser les rainures |
| Drill slots overlap (%) | Sobreposição nos rasgos (%) | — | — | Superposición en ranuras (%) | Recouvrement des rainures (%) |
| Last Drill | Último furo | — | — | Último agujero | Dernier perçage |
| Zeros | Zeros | Zeros | — | Ceros | Zéros |
| Slots | Rasgos | Ranhuras | — | Ranuras | Rainures |

## Mantidos em inglês

Gerber, Excellon, Geometry, CNC Job, G-code, Plot Area, NCC, Paint, Cutout,
Isolation, Drilling, Panelize, Solder Paste, Rules Check, Tools Database,
Mouse bites, os nomes dos perfis de pós-processador (GRBL_11, Marlin...),
RPM, ASF e DPI.

## Antes de aplicar

- A ajuda e os ícones são localizados pelo rótulo canônico
  (`I18n.sources`). Mover um rótulo fixo para o catálogo exige manter a
  chave antiga como alias, ou a ajuda desse campo some.
- Os testes que comparam textos precisam ser atualizados junto.
- `TEXTOS_INTERFACE.md` passa a citar este glossário como regra.

## Rodada dos painéis secundários (26/12/2026)

Milling, Calculadoras, Copper Thieving, Fiducials, Optimal, Paint e as
mensagens "Cancelado." de Calibração, Fiducials, Align e QR Code passaram a
usar `UiTerms.t`. Termos novos: Calculators, Units Calculator, V-Shape Tool
Calculator, Calculate, ElectroPlating Calculator, Dimensions, Board
Length/Width, Current Density (ASF), Copper Growth (µm), Current (A), Time
(min), Generate Geometry for Drills/Slots, Cancelled., Box, Side, Include,
Robber bar, Manual, Circular, Pairs. A ajuda de "Pairs" e "Side" ganhou o
alias em inglês em `PanelHelpCatalog`.
