# FlatCAM FX Beta 12

20 de dezembro de 2026. Versão para testes práticos em Windows x64, com Java
incluído.

- **NCC e Paint com Lines** geram os trajetos cerca de 25% mais rápido em
  placas com muitos pads. Nas medições, os trajetos saíram idênticos aos da
  Beta 11.
- **Rest Machining** ficou de 3% a 9% mais rápido nas placas medidas, também
  com o mesmo resultado.
- Não há mudanças de interface, de parâmetros ou de formato de projeto.

## Instalar ou atualizar

Feche o FlatCAM FX e execute o MSI `FlatCAM-FX-0.1.0-beta.12-windows-x64-setup.msi`
ou o instalador EXE, na mesma conta do Windows da instalação anterior. O
MSI 0.1.120 usa a família de atualização da Beta 11 (MSI 0.1.110).
Mantenha projetos e arquivos pessoais fora da pasta do aplicativo.

Para usar a versão portátil, extraia todo o ZIP e abra `FlatCAM FX Beta.exe`.
Os pacotes são distribuídos sem assinatura digital.

## O que conferir

Em uma placa com muitos pads, gere uma limpeza NCC com o método Lines na
Beta 11 e na Beta 12, com os mesmos parâmetros, e compare o tempo e os
trajetos. Faça o mesmo com Rest Machining usando duas ou três fresas. Se os
trajetos forem diferentes, relate a placa, o método, as fresas e os
parâmetros.
