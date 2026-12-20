# Documentação do FlatCAM FX

Na raiz de `flatcam-next` ficam apenas o [README](../README.md), o
[CHANGELOG](../CHANGELOG.md), o [plano de paridade](../PLANO_PARIDADE.md) e o
[mapa de pendências vigente](../PENDENCIAS_ATUAIS.md). O restante está
organizado por assunto. Notas de cada Beta ficam em [release/](../release/) e
os resumos de evidência em JSON, em [validation/](../validation/).

Documentos com data no nome (`_AAAAMMDD`) registram uma medição ou revisão
daquele dia. Não são atualizados depois, e seus números valem para a revisão
indicada neles.

| Pasta | Conteúdo | Comece por |
|---|---|---|
| [estado/](estado/) | Contexto, progresso, matrizes de paridade e fluxo principal, testes e mapas de pendências anteriores | [CONTEXTO_E_PROGRESSO](estado/CONTEXTO_E_PROGRESSO.md), [TESTES](estado/TESTES.md) |
| [cam/](cam/) | NCC (Standard, Seed, Lines, Region Lines, Spiral, Rest), Connect, cobertura, Panelize, Cutout, transformações, comparação com o Python e medições de desempenho | [COMPARACAO_CAM](cam/COMPARACAO_CAM.md), [INVESTIGACAO_CAM](cam/INVESTIGACAO_CAM.md) |
| [cnc/](cnc/) | Geometry → CNC Job, preprocessadores e paridade por controlador, Tools Database, exclusões, roteamento e G-code | [PREPROCESSADORES](cnc/PREPROCESSADORES.md), [GEOMETRY_CNC](cnc/GEOMETRY_CNC.md) |
| [importacao/](importacao/) | Gerber, Excellon, SVG/DXF, `.FlatPrj`, recentes e projeto não salvo | [IMPORT_FORMATS](importacao/IMPORT_FORMATS.md), [COMPATIBILIDADE_FLATPRJ](importacao/COMPATIBILIDADE_FLATPRJ.md) |
| [plot/](plot/) | Renderização, GPU, benchmarks de FPS, multitela/DPI e splash | [PLOT_PERFORMANCE](plot/PLOT_PERFORMANCE.md), [ARQUITETURA_RENDERIZACAO_FUTURA](plot/ARQUITETURA_RENDERIZACAO_FUTURA.md) |
| [interface/](interface/) | Inventário de UI, preferências, editores, tooltips, textos, i18n, Terminal Tcl e auditorias de UX | [UI_INVENTORY](interface/UI_INVENTORY.md), [PREFERENCIAS](interface/PREFERENCIAS.md) |
| [guia/](guia/) | Guia do usuário, copiado para o pacote da Beta por `build-beta.ps1` | [USER_GUIDE](guia/USER_GUIDE.md) |
