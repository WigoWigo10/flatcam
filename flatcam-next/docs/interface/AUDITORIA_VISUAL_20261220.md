# Auditoria visual da interface — 20/12/2026

Base: Beta 12 (`ab60bbae`). Entrada do UX-04 em
[PENDENCIAS_ATUAIS.md](../../PENDENCIAS_ATUAIS.md).

## Método e limites

As capturas são JavaFX reais, geradas pelos 16 testes que aceitam
`-Dflatcam.tests.snapshots=true` (327 imagens em `flatcam-fx/target`, quatro
temas e quatro idiomas). Foram examinadas uma a uma as telas de workspace,
Cutout com recortes internos, Preferências (Geral, Fontes, Rules Check),
revisão de CNC, Tools Database, tabelas compactas, guia em painel estreito,
exclusões CNC e o resumo de geração NCC.

São cenas fora da tela: não mostram foco real, hover, escala física de DPI,
redimensionamento ao vivo nem o comportamento de cliques. Problemas de
**comportamento** só aparecem aqui quando deixam marca visível. A conferência
interativa continua no VAL-03.

## P1 — defeitos visíveis, correção direta

| # | Onde | Problema | Correção sugerida |
|---|---|---|---|
| 1 | Cutout › recortes internos | Rótulo do checkbox cortado: **"Multi-De..."** | Dar largura mínima à coluna do rótulo ou quebrar em duas linhas |
| 2 | Tools Database, lista | Cabeçalho **"Dia"** cortado (Diâmetro) | Largura mínima da coluna ou abreviação explícita "Ø" |
| 3 | Lista de Atalhos, revisão de CNC (1º aviso), exclusões CNC (rodapé) | Textos explicativos em **uma linha com reticências**, sem como ler o resto | `wrapText` nesses rótulos ou tooltip com o texto inteiro |
| 4 | Cutout (resumo), exclusões ("Retângulo por coordenadas (MM)"), resumo NCC ("[MM]") | Unidade em **"MM" maiúsculo**, enquanto o resto da interface usa "mm" | Um formatador único de unidade para exibição |
| 5 | Resumo NCC ("Parâmetros usados na geração") | Valor cru **"Connect: false"** e decimais sem arredondamento ("0.1981234567 mm", "1.23456789") | Exibir Sim/Não e respeitar a precisão configurada |
| 6 | Cutout (resumo) | **".4 MM/passe"**, sem o zero à esquerda | Usar o mesmo formatador numérico dos campos |
| 7 | Barra de progresso | Mostra **"0%"** com o app ocioso | Ocultar o rótulo (ou a barra) quando não há tarefa |

## P2 — layout e estilo

| # | Onde | Problema | Sugestão |
|---|---|---|---|
| 8 | Revisão de CNC, "Detalhes da ferramenta" | Rótulo e valor na **mesma cor de link**; tudo parece clicável e nada se destaca | Rótulo em cor de texto secundário, valor em texto normal; manter o link só no rótulo/ícone |
| 9 | Revisão de CNC | "Travel Z: 3" e "Retração / Travel Z efetivo: 4 mm" na mesma grade confundem | Mostrar só o efetivo e mencionar o configurado entre parênteses (já existe no texto) |
| 10 | Revisão de CNC | Números alinhados à esquerda na tabela; nas tabelas compactas, centralizados | Padronizar números à direita (ou centro) em todas as tabelas |
| 11 | Tools Database | Faixa vazia de ~130 px à direita das colunas; 8 botões numa linha só | Deixar as colunas de parâmetros crescerem; separar ações da base (Nova/Importar/Exportar/Salvar) das da ferramenta |
| 12 | Tools Database | Campos desabilitados (Depth/Pass, Dwell Time) quase iguais aos habilitados | Reforçar o estilo de desabilitado no tema |
| 13 | Cutout › recortes internos | 7 botões em linhas de largura irregular; tabela com várias linhas vazias para 2 itens | Agrupar ações (seleção / desenho) em barras alinhadas; altura da tabela proporcional ao conteúdo, com mínimo |
| 14 | Plot | Caixa de coordenadas (Dx/Dy/X/Y) cobre o canto inferior esquerdo e o eixo | Fundo translúcido menor ou mover para a barra de status, onde X/Y já aparecem |
| 15 | Preferências › Rules Check | Cada regra ocupa duas linhas ("verificar" + valor) | Uma linha por regra: checkbox que habilita o campo ao lado |
| 16 | Árvore de Preferências | Ordem dos nomes inconsistente: "Gerber: Exibição" e "Exportação: Gerber" | Um padrão só, com o objeto primeiro ("Gerber: Exportação") |
| 17 | Workspace | Área de log vazia ocupa ~20% da altura | Painel recolhível, ou altura inicial menor |
| 18 | Árvore do Projeto (tema escuro) | Grupos (Gerbers, Excellon...) sem indicador de expandir, iguais a rótulos | Mostrar seta ou contagem de objetos |

## Decisão de produto — idioma dos parâmetros

A interface em português mistura rótulos traduzidos com nomes em inglês fixos no
código: *Multi-Depth, Dwell, Feedrate Z, Spindle RPM, Strategy, Over Z,
Milling Type, Isolation Type, Extra Cut*, valores como *AROUND, Climb, Both,
General, Path* e "Plot Area". O catálogo pt-BR em si está completo: só 2 das
4.001 chaves repetem o inglês.

[TEXTOS_INTERFACE.md](TEXTOS_INTERFACE.md) preserva de propósito os nomes
técnicos do FlatCAM, para quem vem do Python e da documentação CNC. O problema
é a **mistura**: no mesmo painel aparecem "Profundidade efetiva" e "Depth / Pass",
"Avanço XY" e "Feedrate Z". É preciso escolher uma regra:

- **A:** traduzir tudo e mostrar o nome original no tooltip;
- **B:** manter os nomes em inglês dos parâmetros e trocar os traduzidos
  equivalentes (Avanço XY → Feedrate XY) para ficar consistente;
- **C:** rótulo traduzido com o nome original entre parênteses só onde houver
  espaço.

## Próximo passo sugerido

Corrigir os P1 (pequenos e independentes) e os itens 8–10 da revisão de CNC, com
testes de captura antes/depois. Os demais P2 e a regra de idioma dependem de
escolha de layout.

Glossário proposto para a regra A: [GLOSSARIO_TRADUCAO.md](GLOSSARIO_TRADUCAO.md).

## Aplicado em 2026-12-20 (não commitado)

- Glossário, regra A: nova classe `UiTerms` (flatcam-fx). Os rótulos fixos em inglês de
  Recorte, Recorte interno, Furação, CNC da Geometry, Áreas de exclusão, Revisão CNC,
  Calculadoras e a coluna "Dia" da Base de ferramentas passam a ser traduzidos. A ajuda
  continua sendo encontrada pelo nome original (`I18n.sources`), e o título do tooltip
  mostra "Tradução (Original)".
- P1 #1: "Multi-Depth" virou "Várias passadas"; o rótulo deixa de ser cortado na largura
  atual (confirmar na captura).
- P1 #2: a coluna "Dia" virou "Ø".
- P1 #3: a introdução dos atalhos, os avisos da revisão CNC e a nota das exclusões quebram a
  linha (`minHeight = USE_PREF_SIZE`).
- P1 #4: unidades em minúsculas no resumo do Recorte interno, no título das exclusões e na
  receita do NCC.
- P1 #5: a receita do NCC mostra Sim/Não e números arredondados a 4 casas.
- P1 #6: o zero à esquerda é restaurado (".4" vira "0.4") no resumo do Recorte interno; o
  resumo usa "passada".
- P1 #7: a porcentagem da barra de progresso fica oculta quando parada em 0%.
- P2 #8: na revisão CNC, só o rótulo é link; o valor usa a cor de texto normal.
- P2 #9: o "Travel Z" configurado não se repete quando a linha "Retração / Travel Z efetivo" já aparece.
- P2 #10: os números da tabela da revisão ficam alinhados à direita; os cabeçalhos têm largura mínima
  para não cortar "Altura de deslocamento".
- Capturas: antes (Beta 12) e depois, geradas com -Dflatcam.tests.snapshots=true.
- Pendente: P2 #11–18, os rótulos traduzidos da Base de ferramentas
  (`ToolsDatabaseFields`) e os termos restantes do glossário que ainda vêm do catálogo
  com nomes antigos ("passe", "Pré-processador").
