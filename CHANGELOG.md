# Histórico de alterações

As alterações relevantes do PDF Studio serão registradas neste arquivo.

O formato segue a convenção Keep a Changelog. As versões usam a numeração SemVer quando aplicável.

## [Em desenvolvimento]

## [3.0.5]

### Adicionado
- Atualizador integrado nas Configurações, com consulta às releases do GitHub e seleção do APK compatível com a arquitetura do dispositivo.
- Download com progresso e verificação SHA-256 antes da instalação.

### Segurança
- Validação do identificador do pacote, da versão e da integridade do APK antes de abrir o instalador do Android.
- Instalação pelo fluxo oficial do Android, com confirmação do usuário.


## [3.0.4]

### Alterado
- Geometria do scanner migrada para o OpenCV 5.1.
- Atualização das bibliotecas kotlinx serialization (1.13.0) e coroutines (1.11.0).

### Adicionado
- Atualizador integrado às Configurações, com consulta às releases do GitHub e seleção automática do APK pela arquitetura.
- Download dentro do aplicativo com progresso e validação SHA-256 antes da instalação.

### Segurança
- O APK é validado pelo identificador do pacote, versão e integridade antes de abrir o instalador do Android.
- A instalação usa o fluxo oficial do Android e exige confirmação do usuário.

## [3.0.3]

### Alterado
- Compactação de resultados em ZIP diretamente no disco ao compartilhar vários arquivos.
- O CI também compila o APK otimizado.

### Adicionado
- Cancelamento de operações de ferramentas, com verificação entre arquivos e etapas.

## [3.0.2]

### Alterado
- Entradas de ferramentas são lidas sob demanda. A combinação e a criação de ZIP processam arquivos a partir do disco.
- Editores de digitalização e controles de reordenação foram separados em arquivos próprios.

### Corrigido
- A gravação de anotações usa substituição atômica do arquivo salvo.
- O CI executa testes instrumentados em emulador Android.

### Segurança
- Documentos locais são excluídos das regras de backup e transferência.

## [3.0.1]

- Versão-base documentada no README do repositório.
