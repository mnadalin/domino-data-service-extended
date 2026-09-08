# Domino Data Service NEXT (DAX) — Specifica Generale

## Indice

- [Domino Data Service NEXT (DAX) — Specifica Generale](#domino-data-service-next-dax--specifica-generale)
	- [Indice](#indice)
	- [1. Obiettivo e architettura](#1-obiettivo-e-architettura)
	- [2. Configurazione "Collection"](#2-configurazione-collection)
	- [3. Comportamento della Collection](#3-comportamento-della-collection)
	- [4. Configurazione "Document"](#4-configurazione-document)
	- [5. Comportamento dei metodi Document](#5-comportamento-dei-metodi-document)
	- [6. Operazioni bulk (Documents)](#6-operazioni-bulk-documents)
	- [7. Introspezione del design](#7-introspezione-del-design)
	- [8. Formato delle risposte e gestione errori](#8-formato-delle-risposte-e-gestione-errori)
	- [9. API di gestione delle configurazioni ($config)](#9-api-di-gestione-delle-configurazioni-config)
	- [10. Nota implementativa](#10-nota-implementativa)

## 1. Obiettivo e architettura

DAX è un framework di accesso a viste e documenti Domino tramite API REST, configurabile via documenti anziché con codice scritto per ogni singola API. Il motore — l'applicazione Domino che ospita le configurazioni (es. `dax.nsf`) — espone un'unica XPage (`api.xsp`) come punto di ingresso HTTP e un Java Bean generico che legge la configurazione ed esegue l'operazione richiesta. Ogni configurazione indica un **database di destinazione**, che può coincidere col motore stesso o essere un NSF distinto.

```
/dax.nsf/api.xsp/<APINAME>/{...}
```

**APINAME è una chiave univoca a livello globale**: identifica esclusivamente un'unica configurazione, di tipo `Collection` oppure `Document` (mai entrambe sotto lo stesso nome). Il dispatcher risolve la configurazione con un semplice lookup per nome; il tipo trovato determina quali metodi HTTP sono ammessi:

| Config | Metodo | Path | Operazione |
|---|---|---|---|
| Collection | GET | `/APINAME` | Elenco/ricerca |
| Document | GET | `/APINAME/{id}` | Lettura documento |
| Document | POST | `/APINAME` | Creazione documento |
| Document | PATCH | `/APINAME/{id}` | Modifica documento |
| Document | DELETE | `/APINAME/{id}` | Cancellazione documento |
| entrambe | GET | `/APINAME/$design` | Introspezione (§7) |

L'identificazione del documento nel path (`{id}`) accetta sia l'**UNID** sia il **NoteID**: si distinguono per lunghezza (l'UNID è sempre una stringa esadecimale di 32 caratteri, il NoteID più corto), senza bisogno di indicare separatamente quale dei due è stato fornito. Il NoteID non è stabile tra repliche diverse dello stesso database: è comodo per un uso immediato (es. nello stesso ciclo ricerca→lettura), ma l'UNID resta il riferimento da usare per un'identificazione duratura. Le configurazioni sono lette direttamente ad ogni richiesta, senza cache. L'autenticazione è quella nativa Domino (sessione HTTP autenticata): l'accesso ai dati è governato dalle ACL del database di destinazione.

## 2. Configurazione "Collection"

| Campo | Descrizione |
|---|---|
| **Nome API (APINAME)** | Identificatore univoco (globale) usato nel path. |
| **Database di destinazione** | Server (opzionale) + percorso NSF. |
| **Vista di supporto** | Opzionale. Se presente: fornisce le colonne per le "Proprietà restituite" e delimita l'ambito su cui operano le ricerche FT/DQL. Se assente: le "Proprietà restituite" sono un elenco libero di campi e le ricerche operano sull'intero database. |
| **Proprietà restituite** | Con vista di supporto: colonne selezionate (multi-valore, ordinate), ciascuna con alias di output opzionale. Senza vista di supporto: elenco libero di campi (nome, alias, tipo dichiarato — testo/numero/data/booleano/multivalore). |
| **Riferimento documento** | Incluso sempre, per default, in ogni risultato: il `NoteID` della entry/documento, a costo zero (già disponibile dalla scansione della vista o dal documento aperto durante una ricerca FT/DQL). Include anche l'`UNID` quando ottenibile senza operazioni aggiuntive per riga — tipicamente nei risultati da ricerca FT/DQL, dove il documento è già aperto; nel semplice browsing di una vista di supporto comporterebbe una lookup aggiuntiva per riga, da valutare in fase di implementazione. |
| **Formule di trasformazione** | Coppie (proprietà, formula) applicate al valore prima di restituirlo. |
| **Metodi di ricerca abilitati** | `FT Search` e/o `Domino Query Language`. **Obbligatorio almeno uno se non c'è vista di supporto**; opzionali se la vista di supporto è presente (in quel caso la Collection può anche limitarsi a restituire le entry della vista, senza ricerca). |
| **Parametri di ricerca** | Elenco dei parametri che il client può fornire (nome, tipo, obbligatorio/opzionale) — es. `codiceCliente`, `data`. Indipendenti dalle proprietà restituite: un parametro di ricerca non deve necessariamente comparire in output. |
| **Formula di validazione dei parametri** | Valutata per prima sui parametri ricevuti: rifiuta la richiesta con `400 Bad Request` se assenti, incoerenti o non validi. |
| **Formula di generazione query FT** | Riceve i parametri validati e produce la stringa di query FT. Obbligatoria se FT Search è abilitato. |
| **Formula di generazione query DQL** | Riceve i parametri validati e produce la query DQL. Obbligatoria se DQL è abilitato. |
| **Formula di selezione fissa** | Filtro opzionale sempre applicato in AND, indipendente dai parametri del client (es. vincoli di visibilità). |
| **Ordinamento predefinito** | Campo/colonna e direzione; sovrascrivibile da richiesta. |
| **Paginazione** | Dimensione pagina di default/massima; parametri `start`/`count`. |
| **Stato** | Attivo/disattivo. |

## 3. Comportamento della Collection

Flusso di una richiesta `GET /APINAME`:

1. Se sono presenti parametri di ricerca, viene eseguita la formula di validazione: in caso di esito negativo la richiesta si ferma con `400 Bad Request`.
2. Se non ci sono parametri di ricerca e la Collection ha una vista di supporto, si comporta come un semplice elenco della vista, con la formula di selezione fissa applicata.
3. Altrimenti vengono eseguite le formule di generazione query per i metodi abilitati (FT e/o DQL) sui parametri validati; se entrambi i metodi sono abilitati, il client ne seleziona uno esplicitamente (parametro `mode`) oppure il motore li combina in AND — dettaglio da fissare in implementazione.
4. Ordinamento e paginazione si applicano al risultato finale, indipendentemente da come è stato prodotto.

Questo meccanismo risolve anche la ricerca su campi non restituiti in output: i "Parametri di ricerca" sono un'interfaccia indipendente dalle "Proprietà restituite", e la formula di generazione query può referenziare qualunque item del documento, non solo quelli esposti nel risultato.

Ogni elemento del risultato porta con sé il proprio `NoteID` (ed eventualmente l'`UNID`, §2): è il riferimento con cui il client richiama poi la Document API corrispondente per prelevare, modificare o eliminare quel documento.

## 4. Configurazione "Document"

| Campo | Descrizione |
|---|---|
| **Nome API (APINAME)** | Identificatore univoco (globale). |
| **Database di destinazione** | Server + percorso NSF. |
| **Metodi abilitati** | Sottoinsieme di `GET`, `POST`, `PATCH`, `DELETE` (da zero a tutti). |
| **Form di riferimento** | `Singolo` (un form fisso per tutti i documenti, non indicato né modificabile dal client); `Multiplo` (elenco di form ammessi in configurazione — il client ne sceglie uno in POST e può cambiarlo via PATCH, sempre tra quelli ammessi); `Vuoto` (nessun form prefissato — il client lo indica ad ogni POST, senza whitelist, e può usarne uno diverso ogni volta). In `Multiplo`/`Vuoto` il form desiderato è indicato tramite un campo riservato del payload (es. `_form`). |
| **Campi leggibili (GET)** | Elenco campi + alias, oppure flag "Tutti". |
| **Campi modificabili (PATCH)** | Elenco campi ammessi in modifica, oppure flag "Tutti". |
| **Campi inseribili (POST)** | Elenco campi ammessi in creazione, oppure flag "Tutti". |
| **Modalità computewithform** | `Sempre` (automatico su ogni POST/PATCH), `A scelta del chiamante` (parametro di richiesta), `Vietato` (mai eseguito). |
| **Formula di validazione (pre-computewithform)** | Una per metodo di scrittura abilitato (POST/PATCH/DELETE); valutata **prima** di un eventuale computewithform. |
| **Formula di validazione aggiuntiva (post-computewithform)** | Opzionale, per POST/PATCH; valutata solo se il computewithform viene effettivamente eseguito, dopo di esso. |
| **Formule di trasformazione** | Applicabili in lettura (GET) e per normalizzare i valori in ingresso (POST/PATCH). |
| **Dimensione massima batch** | Numero massimo di elementi accettati in una chiamata bulk (§6). Oltre il limite la richiesta è rifiutata per intero con `400 Bad Request`, prima di qualunque elaborazione. |
| **Stato** | Attivo/disattivo. |

Un campo presente nel payload POST/PATCH ma non incluso nell'elenco autorizzato per quel metodo fa rifiutare l'intera richiesta con `403 Not Authorized`.

## 5. Comportamento dei metodi Document

- **GET**: restituisce solo i "Campi leggibili" (o tutti), con le trasformazioni di output applicate.
- **POST**: se `Form di riferimento` è `Multiplo`/`Vuoto`, risolve e valida per primo il form richiesto (whitelist in `Multiplo`, nessun vincolo in `Vuoto`) → verifica l'autorizzazione dei campi in payload (403 se non conforme) → validazione pre-computewithform → computewithform secondo la modalità configurata → validazione post-computewithform, se definita e se il computewithform è stato eseguito → salvataggio.
- **PATCH**: stesso flusso di POST (incluso l'eventuale cambio di form in modalità `Multiplo`), aggiornamento parziale sui soli campi passati e autorizzati.
- **DELETE**: validazione (se presente) come controllo di ammissibilità; se fallisce, la cancellazione è rifiutata con errore esplicativo. Non prevede computewithform.
- **Modalità `Vietato`**: se il chiamante richiede esplicitamente l'esecuzione del computewithform, la richiesta viene rifiutata.

## 6. Operazioni bulk (Documents)

Per prelevare, creare, modificare o eliminare più documenti in un'unica chiamata, ogni API Document espone quattro rotte aggiuntive sotto lo stesso APINAME — non una configurazione separata, ma nuove rotte sulla stessa configurazione, così i permessi sui campi, il form di riferimento, il computewithform e le validazioni restano gli stessi, senza duplicazioni. Servono quattro path distinti (con prefisso riservato `$`, come `$design`/`$config`) perché sia la lettura sia la creazione bulk usano POST e non potrebbero condividere lo stesso path:

| Metodo | Path | Operazione | Disponibile se... |
|---|---|---|---|
| POST | `/APINAME/$read` | Lettura di più documenti | `GET` abilitato |
| POST | `/APINAME/$create` | Creazione di più documenti | `POST` abilitato |
| PATCH | `/APINAME/$edit` | Modifica di più documenti | `PATCH` abilitato |
| DELETE | `/APINAME/$delete` | Cancellazione di più documenti | `DELETE` abilitato |

Non serve un'abilitazione separata: ciascuna rotta bulk è disponibile esattamente quando lo è il corrispondente metodo in "Metodi abilitati" (§4).

**Payload**: `$read` e `$delete` ricevono un elenco di identificatori (`{ "ids": [...] }`, UNID o NoteID indifferentemente, §1); `$create` un elenco di oggetti da creare; `$edit` un elenco di coppie identificatore/campi da modificare.

**Semantica best-effort**: ogni elemento del batch è elaborato indipendentemente dagli altri, con le stesse regole della corrispondente operazione singola (§4/§5) — autorizzazione dei campi, risoluzione del form, computewithform, formule di validazione. Un elemento che fallisce non blocca gli altri: la risposta riporta un esito per elemento, non un tutto-o-niente.

```json
{
  "status": "ok",
  "data": [
    { "id": "...", "status": "ok", "data": { ... } },
    { "id": "...", "status": "error", "error": { "code": "NOT_AUTHORIZED", "message": "..." } }
  ],
  "meta": { "total": 2, "ok": 1, "error": 1 }
}
```

La "Dimensione massima batch" (§4) è invece un limite tutto-o-niente: una richiesta che la supera è rifiutata per intero con `400 Bad Request`, prima di elaborare qualunque elemento.

## 7. Introspezione del design

```
GET /dax.nsf/api.xsp/<APINAME>/$design
```

Per un'API **Collection**: nome, database, vista di supporto (se presente) con la relativa selection formula (sempre esposta), proprietà restituite, metodi di ricerca abilitati, elenco dei parametri di ricerca (nome, tipo, obbligatorietà — sempre esposto), formula di selezione fissa (sempre esposta). **La formula di validazione dei parametri e le formule di generazione query FT/DQL non vengono mai esposte**, essendo logica interna al pari delle formule di validazione.

Per un'API **Document**: nome, database, metodi abilitati, modalità del form di riferimento (con l'elenco dei form ammessi se `Multiplo`), campi autorizzati per metodo, modalità computewithform, dimensione massima batch e rotte bulk disponibili (§6), e un'indicazione booleana di quali metodi hanno una formula di validazione associata. Il contenuto delle formule di validazione non viene mai esposto.

## 8. Formato delle risposte e gestione errori

```json
{
  "status": "ok",
  "data": [ ... ],
  "meta": { "total": 0, "start": 0, "count": 0 }
}
```

```json
{
  "status": "error",
  "errors": [ { "code": "NOT_AUTHORIZED", "message": "..." } ]
}
```

Codici HTTP indicativi: `200` (GET/PATCH), `201` (POST), `204` (DELETE), `400` (richiesta malformata, o parametri di ricerca non validi su una Collection), `403` (campo non autorizzato, computewithform vietato ma richiesto, metodo non abilitato, form non ammesso), `404` (API o documento non trovato), `422` (fallimento di una formula di validazione su un'operazione di scrittura Document), `500` (errore interno).

## 9. API di gestione delle configurazioni ($config)

Oltre alle API applicative (Collection/Document), il motore espone una API di sistema per gestire via REST le configurazioni stesse, riservata agli amministratori. Usa il prefisso riservato `$config` (come `$design`, non utilizzabile come APINAME, che non può iniziare con `$`):

| Metodo | Path | Operazione |
|---|---|---|
| GET | `/$config` | Elenco di tutte le configurazioni (Collection e Document); filtrabile per tipo con `?type=collection\|document`. |
| GET | `/$config/{APINAME}` | Dettaglio completo di una configurazione. |
| POST | `/$config` | Crea una nuova configurazione (payload con il tipo e tutti i campi del modello, §2/§4). |
| PATCH | `/$config/{APINAME}` | Modifica una configurazione esistente. |
| DELETE | `/$config/{APINAME}` | Elimina una configurazione. |

- **Autorizzazione**: tutte le operazioni sono riservate agli utenti Domino in possesso di uno specifico ruolo ACL **sul database del motore** (non sul database di destinazione delle singole API) — es. `[ConfigAdmin]`. Senza quel ruolo la richiesta è rifiutata con `403 Forbidden`, qualunque sia il metodo. Autenticazione nativa Domino, coerentemente col resto del sistema (§1).
- **Contenuto restituito**: a differenza di `$design` (§7), che maschera le formule di validazione, `$config` restituisce la configurazione per intero, formule comprese: è lo strumento con cui un amministratore autorizzato le scrive e modifica.
- **Validazione in creazione/modifica**: nome API univoco a livello globale e non iniziante per `$`; campi obbligatori coerenti col tipo dichiarato (es. una Collection senza vista di supporto deve avere almeno un metodo di ricerca abilitato, §2). La sintassi delle formule non viene validata dal motore in questa fase: un errore in una formula emerge solo all'uso della API corrispondente.
- **Cancellazione**: rimuove il documento di configurazione; le richieste successive su quell'APINAME rispondono `404`, come per un nome mai esistito.
- Formato di risposta ed errori coerenti con §8.

## 10. Nota implementativa

La prima implementazione userà i **REST Services delle XPages** con Java Bean come punto di ingresso: è la via più rapida per partire, con deploy e isolamento per singola NSF. Un plugin OSGi (stessa filosofia del Domino Data Service nativo) resta un'evoluzione possibile in futuro, se il volume di chiamate o il numero di clienti sullo stesso server la giustificheranno.

Per non pregiudicare quella eventuale evoluzione, il codice va strutturato fin da subito in due parti nettamente separate:

- **Motore**: una libreria Java "pura", priva di qualunque import da `com.ibm.xsp.*` o da `ExtLibUtil`, che riceve come argomenti semplici (Session, APINAME, metodo, path, parametri già estratti) e implementa tutta la logica — lettura configurazione, costruzione ed esecuzione delle query, computewithform, validazioni, trasformazioni, serializzazione JSON. Usa solo l'API Notes/Domino classica, identica sotto XPages e sotto OSGi.
- **Adattatore XPages**: uno strato sottile che si occupa solo di estrarre metodo HTTP, path e parametri dalla richiesta REST Service e di invocare il motore, senza contenere logica applicativa propria.

Con questa separazione, un eventuale porting a OSGi richiede di riscrivere solo l'adattatore (un `HttpServlet` che estrae gli stessi dati dalla `HttpServletRequest`) e di affrontare i due aspetti che non esistono nella versione XPages — la risoluzione multi-tenant del database di configurazione (nell'OSGi il motore gira a livello di server, non di singola NSF) e il packaging/deploy come Update Site — mentre il motore migra invariato.