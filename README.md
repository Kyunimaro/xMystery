# xMystery

Plugin Paper 1.21.11 (Java 25) con sistema di magie, bastone, mana e altare arcano.

## Struttura

```
xMystery/
├── pom.xml
└── src/main/
    ├── java/com/xmystery/kn/
    │   ├── api/                    # Hook PlaceholderAPI / WorldGuard / Lands
    │   ├── commands/               # /xmystery + sub-command pattern
    │   │   └── subcommands/
    │   ├── database/               # HikariCP + SQLite/MySQL/MariaDB
    │   ├── listeners/              # Wand / Altar / Player lifecycle
    │   ├── manager/                # Config / Magic / Mana
    │   ├── models/                 # Records: MagicBook, UserData, WandData
    │   ├── utils/                  # ColorUtils (MiniMessage + legacy)
    │   └── xMystery.java           # Main JavaPlugin
    └── resources/
        ├── plugin.yml
        ├── config.yml
        ├── magics.yml
        └── messages.yml
```

## Build

```bash
mvn clean package
```

Output: `target/xMystery-1.0.0.jar`

Le librerie runtime (HikariCP, SQLite/MySQL/MariaDB JDBC) sono **shaded** e
**rilocate** sotto `com.xmystery.kn.libs.*` per evitare conflitti con altri plugin.

## Comandi

| Comando | Permission | Descrizione |
|---|---|---|
| `/xmystery help` | — | Lista comandi |
| `/xmystery reload` | `xmystery.command.reload` | Ricarica config |
| `/xmystery list` | `xmystery.command.list` | Elenco libri |
| `/xmystery altar` | `xmystery.command.altar` | Apre l'Altare |
| `/xmystery give <p> <id>` | `xmystery.command.give` | Dà un libro |
| `/xmystery reset <p>` | `xmystery.command.reset` | Reset dati giocatore |

Aliases: `/xm`, `/mystery`. Permesso wildcard: `xmystery.admin`.

## PlaceholderAPI

- `%xmystery_mana%` — mana corrente
- `%xmystery_max_mana%` — mana massimo
- `%xmystery_mana_bar%` — barra grafica
- `%xmystery_book%` — id libro equipaggiato

## Database

Default: SQLite (`plugins/xMystery/xmystery.db`) anche con `database.enabled: false`.
Per MySQL/MariaDB: imposta `enabled: true`, `type: mysql|mariadb` e le credenziali.
La password può essere letta dalla variabile d'ambiente `XMYSTERY_DB_PASSWORD`.

Schema:
- `xmystery_users (uuid PK, mana, equipped_book)`
- `xmystery_unlocks (uuid, book_id, PK uuid+book_id)`

## Note implementative

- **Wand**: identificato da PersistentDataKey `xmystery:wand`. Il drop su morte
  segue `wand.drop-on-death`. Su respawn viene ridato nello slot configurato.
- **Cast**: raycasting con `World.rayTrace` fino a `ray-distance`; animazione
  beam in scheduler a 2 tick/step (≈10 blocchi/sec) per non essere "troppo veloce".
- **PvP regions**: il check WorldGuard/Lands è fatto **solo sul punto di impatto**
  (come da spec), non lungo tutto il raggio.
- **Altare**: GUI di dimensione configurabile; il book va nello slot `magic-slot`,
  gli altri slot sono coperti dalla decorazione e bloccati per i click.
- **Auto-save**: task asincrono ogni `database.auto-save-interval` secondi,
  più save su quit/disable.
- **Hook esterni**: tutti via reflection (eccetto PlaceholderAPI che è una
  dipendenza ufficiale ma soft) — il plugin parte anche senza loro.

## Dipendenze hard / soft

- **Hard**: ProtocolLib (per future feature di pacchetti — al momento non usato
  attivamente nel codice ma resta dichiarato come da spec).
- **Soft**: PlaceholderAPI, ItemsAdder, WorldGuard, Lands.
