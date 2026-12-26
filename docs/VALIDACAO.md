# Validação 1.0.0

## Verificações realizadas

- Compilação de release com R8 e redução de recursos.
- Assinatura do APK de distribuição verificada com `apksigner`.
- Manifesto do APK conferido sem permissão de internet.
- Três testes unitários aprovados para limites de corte e conversão de datas.
- Lint sem erros, com 21 avisos e 2 sugestões.
- Variante otimizada instalada no Moto G9 Plus com Android 11.
- Navegação por Favoritos, Menu, Lixeira e Busca verificada no aparelho.
- Busca e edição com salvamento de cópia verificadas usando uma imagem temporária. Os arquivos de teste foram removidos.
- Inicialização sem falhas detectadas no log de execução observado.

## Limites da validação

Não foi realizado teste de carga com 10.000 mídias, nem teste em aparelho Android 10. A exclusão e a restauração de mídias reais não foram exercitadas. O APK de distribuição tem assinatura própria e a validação no aparelho usou a variante otimizada assinada com a chave de depuração.

As opções Sugestões, Localizações e Álbuns compartilhados permanecem reservadas para futuras versões.
