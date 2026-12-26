# Galeria Moto G9 Plus

App Android de galeria de fotos e vídeos para o Moto G9 Plus, com organização inspirada na galeria da Samsung e identidade própria.

Status: versão 1.0.0 implementada em Kotlin e Jetpack Compose. A distribuição do APK está prevista pelas Releases do GitHub.

## Prompt de desenvolvimento

```text
Atue como um desenvolvedor Android sênior. Crie um app de galeria de fotos e vídeos,
otimizado para o Motorola Moto G9 Plus, com organização e navegação inspiradas na
galeria da Samsung (One UI), mas com nome, logotipo e ícones próprios.

APARELHO-ALVO
- Tela de 6,81", 1080x2400 (20:9), com furo da câmera no canto superior esquerdo
- Snapdragon 730G, 4 GB de RAM, armazenamento interno e cartão microSD
- Android 11 (manter compatibilidade com Android 10: minSdk 29)

TECNOLOGIA
- Kotlin, Jetpack Compose, Material 3, arquitetura MVVM
- MediaStore para ler as mídias, Coil para miniaturas, Media3 (ExoPlayer) para vídeos,
  Room para favoritos, Paging 3 para listas grandes
- App 100% offline, sem anúncios, sem rastreamento e sem permissão de internet

FUNCIONALIDADES (versão 1)
1. Aba "Fotos": grade agrupada por data, com pinça para mudar o número de colunas
2. Aba "Álbuns": pastas do aparelho e do microSD, com capa e contagem de itens;
   criar álbum e mover ou copiar arquivos
3. Visualizador em tela cheia: deslizar entre itens, zoom por pinça e toque duplo,
   deslizar para cima para ver detalhes (data, tamanho, resolução, local)
4. Reprodutor de vídeo com barra de progresso, mudo e rotação
5. Seleção múltipla por toque longo e arraste: compartilhar, excluir, mover, favoritar
6. Favoritos e Lixeira (guardar por 30 dias, com restauração)
7. Busca por nome, data e álbum
8. Edição básica: cortar, girar e ajustar brilho e contraste, salvando como cópia

INTERFACE
- Em português do Brasil, com tema claro e escuro
- Estilo One UI: título grande que encolhe ao rolar, cantos arredondados e ações
  principais na parte de baixo, ao alcance do polegar
- Respeitar a área do furo da câmera e a navegação por gestos

DESEMPENHO
- Rolagem fluida com mais de 10.000 itens
- Carregar miniaturas no tamanho exibido, com cache, sem travar a tela principal

CUIDADOS
- Pedir as permissões no momento certo e tratar a recusa
- Confirmar antes de excluir definitivamente; nunca apagar ou sobrescrever o original
  sem autorização
- Tratar as diferenças entre Android 10 e 11 na exclusão, na lixeira e no acesso aos arquivos

FORMA DE ENTREGA
Primeiro apresente a estrutura do projeto e o plano por etapas. Depois implemente uma
etapa por vez, com o código completo e compilável, e espere minha confirmação antes da
próxima. Comece por permissões, grade de fotos e visualizador. No final, explique como
gerar o APK e instalar no celular.
```
