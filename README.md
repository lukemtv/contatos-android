# Contatos

Aplicativo Android de contatos para uso local, focado em privacidade e controle total dos dados.

O projeto foi pensado para funcionar bem em aparelhos Android modernos (incluindo Pixel com GrapheneOS), sem depender de conta, nuvem, Google Play Services, Firebase ou conexão com a internet.

![Ícone do app](app/src/main/ic_launcher-playstore.png)

## Visão geral

**Contatos** é um gerenciador de agenda local com banco de dados próprio (Room/SQLite). Ele permite cadastrar contatos completos, organizar com grupos/tags/favoritos, importar/exportar em VCF e criar backups criptografados no formato do app.

A proposta é simples: seus contatos ficam no aparelho, sob seu controle.

## Principais recursos

### Cadastro completo
- Nome estruturado: prefixo, nome, nome do meio, sobrenome, sufixo
- Apelido, nome preferido e pronúncia/fonético
- Foto do contato (armazenada localmente no app)
- Empresa, cargo e departamento
- Notas

### Múltiplos campos por contato
- Telefones (celular, casa, trabalho, principal, WhatsApp, fax, pager, personalizado), com ramal, observação e marcador de principal
- E-mails (pessoal, profissional, acadêmico, secundário, personalizado), com marcador de principal
- Endereços (residencial, comercial, correspondência, personalizado) com rua, número, complemento, bairro, cidade, estado, CEP e país
- Redes/perfis (Telegram, Signal, WhatsApp, Instagram, LinkedIn, X, etc.)
- Sites
- Datas importantes (aniversário e outras)
- Campos personalizados (rótulo + valor)

### Organização
- Favoritos
- Grupos (inclui grupos padrão: Família, Amigos, Trabalho, Clientes)
- Tags
- Arquivados
- Lixeira (restaurar ou excluir definitivamente)
- Bloqueio de contato dentro do app (marcação local)

### Busca e qualidade de dados
- Busca local por nome, telefone, e-mail, empresa, tag e campos personalizados
- Normalização de telefone para comparação/busca
- Detecção de possíveis duplicados (telefone/e-mail/nome parecido)
- Mesclagem manual com confirmação (sem mesclagem automática destrutiva)

### Backup e interoperabilidade
- Importação e exportação **VCF (vCard 3.0)**
- Backup criptografado do app (`.orionbak`) com AES-256-GCM
- Chave derivada por PBKDF2-HMAC-SHA256 (senha definida pelo usuário)
- Restauração de backup com opção de substituir dados existentes
- Compartilhamento de contato por vCard
- QR Code local com vCard do contato

### Privacidade e segurança
- Sem internet no manifesto
- Sem Google Play Services
- Sem Firebase/analytics/rastreamento
- Sem conta/login
- Dados no armazenamento privado do app (Room/SQLite)
- Bloqueio opcional do app por biometria/PIN/credencial do dispositivo
- Opção para bloquear capturas de tela (`FLAG_SECURE`)
- Regras de backup/transferência do Android desativadas (backup é explícito pelo usuário)

## Tecnologias

- **Linguagem:** Kotlin
- **UI:** Jetpack Compose (Material 3)
- **Arquitetura:** MVVM + camadas de dados/domínio/UI
- **Banco local:** Room (SQLite)
- **Preferências:** DataStore
- **Criptografia de backup:** AES-256-GCM + PBKDF2-HMAC-SHA256
- **QR Code:** ZXing (geração local)
- **Build:** Gradle / AGP

## Capturas de tela

| Lista vazia | Novo contato | Detalhe do contato | Lista com contatos |
|---|---|---|---|
| ![Lista vazia](docs/screenshots/01-lista-vazia.png) | ![Novo contato](docs/screenshots/02-novo-contato.png) | ![Detalhe do contato](docs/screenshots/03-detalhe-contato.png) | ![Lista com contatos](docs/screenshots/04-lista-contatos.png) |

> Capturas feitas no emulador Android (SDK/AVD) para demonstração da interface. O app é o mesmo APK/debug local.

## Estrutura do projeto

```text
app/
  src/main/
    java/com/orion/contacts/
      data/
        backup/       # VCF e backup criptografado
        local/        # Room (entities, dao, db)
        repository/   # Regras de acesso/negócio de dados
        settings/     # DataStore
      domain/
        model/        # Modelos de domínio
      ui/
        navigation/   # Rotas Compose
        screens/      # Telas (lista, detalhe, edição, ajustes etc.)
        theme/        # Tema Material 3
      util/           # Utilitários (normalização, intents)
    res/              # Recursos Android (strings, ícone, temas XML)
```

## Compatibilidade

- **minSdk:** 26 (Android 8.0+)
- **target/compileSdk:** 36
- **Java:** 17

O app foi projetado para uso local/offline e para cenários sem serviços Google (como GrapheneOS).

## Build (Arch Linux)

### Pré-requisitos
- JDK 17
- Android SDK (platforms/build-tools compatíveis com o projeto)
- Gradle Wrapper (incluído no repositório)

### Comandos

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk   # ou JDK 17
export ANDROID_HOME="$HOME/Android/Sdk"

./gradlew :app:assembleDebug
```

APK gerado:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Build release:

```bash
./gradlew :app:assembleRelease
```

> Observação: sem `keystore.properties`, o build release usa assinatura de debug para facilitar testes locais.

## Instalação via ADB

```bash
"$HOME/Android/Sdk/platform-tools/adb" install -r app/build/outputs/apk/debug/app-debug.apk
```

## Permissões

O app declara apenas permissões necessárias para recursos opcionais:

- `READ_CONTACTS` / `WRITE_CONTACTS` (integração com provedor de contatos do Android, quando usada)
- `USE_BIOMETRIC` (bloqueio do app)

Não há permissão de internet.

## Privacidade

- Nenhum dado é enviado para servidores pelo app
- Nenhum SDK de analytics/ads
- Nenhuma dependência obrigatória de serviços Google
- Exportações/backups são ações explícitas do usuário

## Limitações conhecidas (estado atual)

- A sincronização/integratação completa com o **Contacts Provider** do Android ainda pode ser expandida (o app já tem base local e VCF)
- O backup é criptografado; a criptografia em repouso do banco/fotos locais ainda pode ser reforçada em versões futuras
- Suíte de testes automatizados ainda precisa ser ampliada

## Roadmap sugerido

- [ ] Sincronização opcional com Contacts Provider (com fallback para Contact Scopes)
- [ ] Criptografia em repouso do banco/fotos (Keystore)
- [ ] Testes unitários e instrumentados (Room, import/export, merge, backup)
- [ ] Polimento UX (câmera, picker de data, miniaturas, acessibilidade)
- [ ] Tela de auditoria de permissões/estado de integração

## Licença

Este projeto está licenciado sob a licença MIT. Veja o arquivo [LICENSE](LICENSE).
