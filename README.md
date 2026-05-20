# Domino Data Service (DAS) — Extended User Guide and Reference

> **IBM Lotus Domino Data Service** is a REST API that is part of **Domino Access Services (DAS)**.  
> It accesses Domino databases over HTTP/HTTPS, with all request and response bodies in **JSON format**.

## Extended User Guide and Reference - Introduction

This repository contains a version of the original User Guide and Reference material converted to Markdown. The content has been expanded with additional details on handling the `Content-Range` header and the undocumented `systemcolumns` parameter, along with updated examples written in modern JavaScript.

All original material remains the property of IBM/HCL.
This publication is intended solely to improve the accessibility and discoverability of this information, which is otherwise difficult to find.

---

## Table of Contents

- [Domino Data Service (DAS) — Extended User Guide and Reference](#domino-data-service-das--extended-user-guide-and-reference)
	- [Extended User Guide and Reference - Introduction](#extended-user-guide-and-reference---introduction)
	- [Table of Contents](#table-of-contents)
	- [Overview](#overview)
	- [Administration](#administration)
		- [Installing OSGI Files (Release 8.5.3 only)](#installing-osgi-files-release-853-only)
		- [Enabling Web Browsers](#enabling-web-browsers)
		- [Enabling DAS on a Server](#enabling-das-on-a-server)
		- [Enabling DAS on a Database](#enabling-das-on-a-database)
		- [Security](#security)
	- [Accessing the API](#accessing-the-api)
		- [URL Structure](#url-structure)
		- [Request Headers](#request-headers)
		- [Request Body](#request-body)
		- [Response Headers](#response-headers)
		- [Response Body \& JSON Formatting](#response-body--json-formatting)
			- [Elements](#elements)
			- [Arrays](#arrays)
			- [Objects](#objects)
			- [Value Types](#value-types)
			- [Attachments](#attachments)
	- [API Reference](#api-reference)
		- [Database Collection GET](#database-collection-get)
		- [Document GET](#document-get)
		- [Document DELETE](#document-delete)
		- [Document PATCH](#document-patch)
		- [Document PUT](#document-put)
		- [Document Collection GET](#document-collection-get)
		- [Document Collection POST](#document-collection-post)
		- [View/Folder Collection GET](#viewfolder-collection-get)
		- [View/Folder Design GET](#viewfolder-design-get)
		- [View/Folder Entries GET](#viewfolder-entries-get)
			- [Pagination](#pagination)
			- [Filtering](#filtering)
			- [Sorting \& Key Lookup](#sorting--key-lookup)
			- [Output](#output)
			- [The `systemcolumns` Parameter](#the-systemcolumns-parameter)
			- [The `Content-Range` Response Header](#the-content-range-response-header)
		- [View/Folder Entries POST](#viewfolder-entries-post)
		- [View/Folder Entries PUT](#viewfolder-entries-put)
		- [View/Folder Entry DELETE](#viewfolder-entry-delete)
		- [View/Folder Entry PUT](#viewfolder-entry-put)
	- [Programming Examples](#programming-examples)
		- [GET Request](#get-request)
		- [POST Request](#post-request)
		- [PATCH Request](#patch-request)
		- [DELETE Request](#delete-request)
		- [Loading a Full View (Paginated)](#loading-a-full-view-paginated)
	- [Troubleshooting](#troubleshooting)
		- [Verifying OSGI Plugins (for 404 errors)](#verifying-osgi-plugins-for-404-errors)
		- [Verifying the HTTP Task (for connection errors)](#verifying-the-http-task-for-connection-errors)
	- [Notices](#notices)
		- [IBM Copyright Notice](#ibm-copyright-notice)
	- [Copyright and Credits](#copyright-and-credits)
	- [Informational Use Disclaimer](#informational-use-disclaimer)

---

## Overview

The Domino Data Service allows you to:

- Obtain information on **databases**, **views**, **folders**, and **documents**
- **Create**, **update**, and **delete** documents

All communication uses standard HTTP/HTTPS. Responses are in JSON format.

---

## Administration

### Installing OSGI Files (Release 8.5.3 only)

For Release 8.5.3, server OSGI files must be installed before the Domino Data Service can be used.

1. Download and install **Domino 8.5.3 Upgrade Pack 1**, which includes the necessary OSGI files.

---

### Enabling Web Browsers

1. Ensure that web browsers are enabled and the server has a fully qualified internet host name.
2. Ensure the HTTP server is running. If it does not start automatically, run from the Domino console:
   ```
   load http
   ```

---

### Enabling DAS on a Server

**If internet site documents are enabled:**

1. Create or edit an internet site document.
2. On the **Configuration** tab, under **Domino Access Services**, select `Data` for **Enabled services**.
3. Save the document.

**If internet site documents are disabled:**

1. Edit the server document.
2. On the **Internet Protocols** tab, click **Domino Web Engine**.
3. Under **Domino Access Services**, select `Data` for **Enabled services**.
4. Save the document.

---

### Enabling DAS on a Database

Both the database **and** each accessible view must be individually enabled.

**Enable the database** (in Domino Designer or Notes):

1. Open the database properties.
2. Click the **Advanced** tab.
3. For **Allow Domino Data Service**, select:
   - `Views only` — restricts access to views
   - `Views and documents` — allows full access

**Enable each view** (in Domino Designer):

1. Open the view properties.
2. Click the **Advanced** tab.
3. Check **Allow Domino Data Service operations**.

> **Note:** Accessing a disabled database returns HTTP `403 Database not allowed for Web Access`.  
> Accessing a disabled view returns HTTP `403 View [ViewName] not allowed for Web Access`.

---

### Security

The service uses standard Domino security. By default, the web engine uses **Basic authentication**; **Session authentication** can also be enabled.

- Secure the server via the Security section of Lotus Domino Administrator Help.
- Secure databases via the ACL. You can grant access to `Anonymous` for unrestricted access, or require credentials for specific access levels.
- Every request must include whatever credentials are required for the desired level of access.

---

## Accessing the API

### URL Structure

The base URL is the internet address of an enabled Domino server, appended with `/api/data`.

**URL patterns:**

| Operation | URL |
|---|---|
| List databases on server | `GET http://{host}/api/data` |
| List views/folders in database | `GET http://{host}/{database}/api/data/collections` |
| View/folder column design | `GET http://{host}/{database}/api/data/collections/name/{name}/design` |
| View/folder entries | `GET http://{host}/{database}/api/data/collections/name/{name}` |
| Single view/folder entry | `GET/PUT/DELETE http://{host}/{database}/api/data/collections/name/{name}/unid/{docunid}` |
| All documents in database | `GET/POST http://{host}/{database}/api/data/documents` |
| Single document | `GET/PUT/PATCH/DELETE http://{host}/{database}/api/data/documents/unid/{docunid}` |

Views and folders can be identified by **name** or by **UNID**:

```
# By name
GET http://{host}/{database}/api/data/collections/name/AllContacts

# By UNID
GET http://{host}/{database}/api/data/collections/unid/CD40A953ABDE036A8525786500660C27
```

**Query parameters** are appended after `?` and separated with `&`:

```
GET http://{host}/{database}/api/data/collections/name/AllContacts?start=0&count=10
```

---

### Request Headers

**For requests that send data (POST, PUT, PATCH):**

| Header | Value |
|---|---|
| `Content-Type` | `application/json` |
| `Accept` | `application/json` |

**For authorization** (when required):

| Header | Value |
|---|---|
| `Authorization` | `username:password` (must be Base64-encoded) |

**Method override** — use when a firewall blocks DELETE or PUT:

| Header | Value | Purpose |
|---|---|---|
| `X-HTTP-Method-Override` | `DELETE` | Send a POST that acts as DELETE |
| `X-HTTP-Method-Override` | `PUT` | Send a POST that acts as PUT |
| `X-HTTP-Method-Override` | `PATCH` | Send a POST that acts as PATCH |

**Range** — for paginated GET operations:

| Header | Value |
|---|---|
| `Content-Range` | `bytes start-end/entityLength` |
| `Range` | `bytes start-end/entityLength` |

---

### Request Body

For POST, PUT, and PATCH operations, provide a JSON object with the document field names and values:

```json
{
  "FirstName": "Barney",
  "LastName": "Bloomberg",
  "EMail": "bbloomberg@example.com",
  "Number": 1.75,
  "Date": ["2011-08-21T20:21:00Z", "2011-08-01T14:38:00Z"],
  "Body": {
    "contentType": "text/html",
    "data": "Just <b>sales</b>.",
    "type": "richtext"
  },
  "City": "New York City"
}
```

> **Tip:** You can copy a GET response body and use it directly as a request body for PUT/PATCH operations. Be sure to remove any attachment data first.

---

### Response Headers

| Method | Key Response Headers |
|---|---|
| `GET` | `200 OK`, `Content-Type: application/json`, `Content-Range` (for paginated results), `Content-Encoding: gzip` |
| `POST` | `201 Created`, `Location: {url of new document}` |
| `PUT` | `200 OK` |
| `DELETE` | `200 OK` |

---

### Response Body & JSON Formatting

For GET operations, the response body is a JSON object or array of objects. Other operations typically have no meaningful response body.

#### Elements

A JSON element is a name-value pair. Names starting with `@` are **system properties**:

```json
"FirstName": "Barney"
"@unid": "5D006566E919779E852578B7004A6019"
```

#### Arrays

```json
"Date": ["2011-08-21T20:21:00Z", "2011-08-01T14:38:00Z"]
```

#### Objects

```json
"Body": { "contentType": "text/html", "data": "Just <b>sales</b>.", "type": "richtext" }
```

#### Value Types

| Type | Format | Example |
|---|---|---|
| String | Quoted | `"FirstName": "Barney"` |
| Number | Unquoted | `"Number": 1.75` |
| Date-time (simple) | ISO 8601 string | `"Date": "2011-09-21T20:21:00Z"` |
| Date-time (strongtype) | Object with `data` + `type` | `"Date": {"data": "2011-08-21T20:21:00Z", "type": "datetime"}` |
| Rich text | Always strongtype object | `"Body": {"contentType": "text/html", "data": "<b>text</b>", "type": "richtext"}` |

Use the `strongtype=true` query parameter on GET requests to receive dates as structured objects instead of plain strings.

#### Attachments

Attachments appear as HTML anchor/image elements inside a rich text value, and are also listed in the `attachments` array:

```json
"Body": {
  "contentType": "text/html",
  "data": "...<a href=\"/db.nsf/0/docid/$FILE/image.gif\">image.gif</a>...",
  "attachments": [
    "/db.nsf/0/docid/$FILE/image.gif"
  ],
  "type": "richtext"
}
```

To retrieve an attachment, send a standard GET to the server address followed by the `href` path. This is a regular HTTP request, not a DAS API call.

> **⚠️ Limitation:** Creating or updating attachments and embedded objects is **not supported**. Attempting to do so returns HTTP `400 Bad Request`. Remove all attachment data before using a GET response as a POST/PUT body.

---

## API Reference

### Database Collection GET

Gets information about all databases on a Domino server.

**Request:**
```
GET http://{host}/api/data?{parameters}
```

**Parameters:**

| Parameter | Description |
|---|---|
| `compact=false` | Does not compact JSON output (compacting removes extra whitespace) |

**Response:** `200 OK` — array of database objects.

| Property | Description |
|---|---|
| `@title` | Title of the database |
| `@filepath` | File path relative to the Domino data directory |
| `@replicaid` | Replica ID of the database |
| `@template` | Design template filename, or empty string |
| `@href` | URL for the View/Folder Collection GET of this database |

**Example:**
```
GET http://server.example.com/api/data
```

```json
[
  {
    "@title": "XPages Extension Library Demo",
    "@filepath": "XPagesExt.nsf",
    "@replicaid": "852578A40076834F",
    "@template": "",
    "@href": "http://server.example.com/XPagesExt.nsf/api/data/collections"
  }
]
```

---

### Document GET

Gets the full content of a single document.

**Request:**
```
GET http://{host}/{database}/api/data/documents/unid/{docunid}?{parameters}
```

**Parameters:**

| Parameter | Description |
|---|---|
| `compact=false` | Does not compact JSON output |
| `hidden=true` | Includes hidden Notes fields (those beginning with `$`) |
| `markRead=false` | Does not mark the document as read on the server |
| `strongtype=true` | Returns date-time fields as structured objects instead of strings |

**Response:** `200 OK` — a single document object.

| Property | Description |
|---|---|
| `@href` | URL for accessing the document |
| `@unid` | Universal ID of the document |
| `@noteid` | Note ID of the document |
| `@created` | Creation date |
| `@modified` | Last modified date |
| `@authors` | Array of document authors |
| `@form` | Design form associated with the document |
| `{itemname}` | Value of each item in the document |

**Example:**
```
GET http://server.example.com/XPagesExt.nsf/api/data/documents/unid/5D006566E919779E852578B7004A6019
```

```json
{
  "@href": "http://server.example.com/XPagesExt.nsf/api/data/documents/unid/5D006566E919779E852578B7004A6019",
  "@unid": "5D006566E919779E852578B7004A6019",
  "@noteid": "906",
  "@created": "2011-06-22T13:32:22Z",
  "@modified": "2011-08-21T14:39:31Z",
  "@authors": ["CN=Robert Perron/OU=Westford/O=IBM"],
  "@form": "Contact",
  "FirstName": "Barney",
  "LastName": "Bloomberg",
  "City": "New York City",
  "Number": 1.75,
  "Date": ["2011-07-21T20:21:00Z", "2011-08-01T14:38:00Z"],
  "Body": {
    "contentType": "text/html",
    "data": "Just <b>sales</b>.",
    "type": "richtext"
  }
}
```

---

### Document DELETE

Deletes a document from the database.

**Request:**
```
DELETE http://{host}/{database}/api/data/documents/unid/{docunid}
```

**Response:** `200 OK`

**Example:**
```
DELETE http://server.example.com/XPagesExt.nsf/api/data/documents/unid/C3F96907EFDD1B1E85257869006AF185
```

---

### Document PATCH

Updates **selected items** in a document. Items not included in the request body are left unchanged.

**Request:**
```
PATCH http://{host}/{database}/api/data/documents/unid/{docunid}?{parameters}
```

If your REST client does not support PATCH, use POST with the override header:
```
POST http://{host}/{database}/api/data/documents/unid/{docunid}?{parameters}
X-HTTP-Method-Override: PATCH
```

**Parameters:**

| Parameter | Description |
|---|---|
| `form={name}` | Associates a Domino form with the document |
| `computewithform=true` | Runs form validation formulas against the data (requires `form`) |

**Request body:** JSON object containing only the fields to update.

**Response:** `200 OK`

**Examples:**

Update a single string field:
```
POST http://server.example.com/XPagesExt.nsf/api/data/documents/unid/D73CD922E372C494852578B600584F03
Content-Type: application/json
Accept: application/json
X-HTTP-Method-Override: PATCH

{"City": "Milngavie"}
```

Update a multi-value date field:
```json
{"Date": ["2011-09-21T20:21:00Z", "2011-09-01T14:38:00Z"]}
```

Update a date field using `strongtype` format:
```json
{"Date": {"data": ["2011-08-21T20:21:00Z", "2011-08-01T14:38:00Z"], "type": "datetime"}}
```

---

### Document PUT

**Replaces all items** in a document with the provided data.

**Request:**
```
PUT http://{host}/{database}/api/data/documents/unid/{docunid}?{parameters}
```

**Parameters:**

| Parameter | Description |
|---|---|
| `form={name}` | Associates a Domino form with the document |
| `computewithform=true` | Runs form validation formulas against the data (requires `form`) |

**Request body:** JSON object containing all fields for the document.

**Response:** `200 OK`

**Example:**
```
PUT http://server.example.com/XPagesExt.nsf/api/data/documents/unid/5D006566E919779E852578B7004A6019
Content-Type: application/json
Accept: application/json

{
  "FirstName": "Barney",
  "LastName": "Bloomberg",
  "City": "New York City"
}
```

---

### Document Collection GET

Gets summary information on all documents in a database.

**Request:**
```
GET http://{host}/{database}/api/data/documents?{parameters}
```

**Parameters:**

| Parameter | Description |
|---|---|
| `compact=false` | Does not compact JSON output |
| `search={query}` | Returns only documents matching a full-text search query |
| `searchmaxdocs={n}` | Limits the number of results from a full-text search |
| `since={ISO8601time}` | Returns only documents modified after the specified time |

**Full-text query syntax:** Wildcards and operators are supported. Keywords must be enclosed in quotes. Use `%20` for spaces in URLs.

**Response:** `200 OK` — array of document summary objects.

| Property | Description |
|---|---|
| `@modified` | Last modification date |
| `@unid` | Universal ID of the document |
| `@href` | URL for the full Document GET |

**Examples:**
```
# All documents
GET http://server.example.com/XPagesExt.nsf/api/data/documents

# Full-text search with limit
GET http://server.example.com/XPagesExt.nsf/api/data/documents?search=macbrown%20OR%20doe&searchmaxdocs=3

# Modified since a date
GET http://server.example.com/XPagesExt.nsf/api/data/documents?since=2011-08-21T20:21:00Z
```

---

### Document Collection POST

Creates a new document in a database.

**Request:**
```
POST http://{host}/{database}/api/data/documents?{parameters}
```

**Parameters:**

| Parameter | Description |
|---|---|
| `form={name}` | Associates a Domino form with the new document |
| `computewithform=true` | Runs form validation formulas against the data (requires `form`) |
| `parentid={unid}` | Creates the document as a response to the specified parent document |

**Request body:** JSON object with field names and values.

**Response:** `201 Created` — `Location` header contains the URL of the new document.

**Examples:**

Create a document:
```
POST http://server.example.com/XPagesExt.nsf/api/data/documents?form=Contact
Content-Type: application/json
Accept: application/json

{
  "FirstName": "Barney",
  "LastName": "Bloomberg",
  "City": "New York City"
}
```

Create a response document:
```
POST http://server.example.com/restTest.nsf/api/data/documents?form=response&parentid=66C087088A5C24E085257869006AF183
Content-Type: application/json
Accept: application/json

{"Title": "Document0112"}
```

---

### View/Folder Collection GET

Gets information about all views and folders in a database.

**Request:**
```
GET http://{host}/{database}/api/data/collections?{parameters}
```

**Parameters:**

| Parameter | Description |
|---|---|
| `compact=false` | Does not compact JSON output |

**Response:** `200 OK` — array of view/folder objects.

| Property | Description |
|---|---|
| `@title` | Name of the view or folder |
| `@folder` | `false` for a view, `true` for a folder |
| `@private` | `false` for shared, `true` for private |
| `@modified` | Last modification date |
| `@unid` | Universal ID of the view or folder |
| `@href` | URL for the View/Folder Entries GET |

**Example:**
```
GET http://server.example.com/XPagesExt.nsf/api/data/collections
```

```json
[
  {
    "@title": "AllContacts",
    "@folder": false,
    "@private": false,
    "@modified": "2011-06-21T15:31:12Z",
    "@unid": "CD40A953ABDE036A8525786500660C27",
    "@href": "http://server.example.com/XPagesExt.nsf/api/data/collections/unid/CD40A953ABDE036A8525786500660C27"
  },
  {
    "@title": "Folder1",
    "@folder": true,
    "@private": false,
    "@modified": "2011-06-03T21:34:31Z",
    "@unid": "A01D1A3F6BEAE5588525786500660E22",
    "@href": "http://server.example.com/XPagesExt.nsf/api/data/collections/unid/A01D1A3F6BEAE5588525786500660E22"
  }
]
```

---

### View/Folder Design GET

Gets the column definitions (design) of a view or folder.

**Request:**
```
GET http://{host}/{database}/api/data/collections/name/{name}/design?{parameters}
GET http://{host}/{database}/api/data/collections/unid/{unid}/design?{parameters}
```

**Parameters:**

| Parameter | Description |
|---|---|
| `compact=false` | Does not compact JSON output |

**Response:** `200 OK` — array of column definition objects.

| Property | Description |
|---|---|
| `@columnNumber` | Position in the view (1-based) |
| `@name` | Internal column name |
| `@title` | Display title of the column |
| `@width` | Column width |
| `@alignment` | Column alignment |
| `@hidden` | `true` if the column is hidden |
| `@response` | `true` if the column is for response documents |
| `@twistie` | `true` if the column is a twistie (expandable) |
| `@field` | `true` if the column is backed by a document field |
| `@category` | `true` if the column is a category column |

**Example:**
```
GET http://server.example.com/XPagesExt.nsf/api/data/collections/name/AllContacts/design
```

```json
[
  {
    "@columnNumber": 1,
    "@name": "$0",
    "@title": "#",
    "@width": 4,
    "@alignment": 0,
    "@hidden": false,
    "@response": false,
    "@twistie": false,
    "@field": false,
    "@category": false
  },
  {
    "@columnNumber": 3,
    "@name": "FirstName",
    "@title": "First Name",
    "@width": 10,
    "@alignment": 0,
    "@hidden": false,
    "@response": false,
    "@twistie": false,
    "@field": true,
    "@category": false
  }
]
```

---

### View/Folder Entries GET

Gets the entries (rows) in a view or folder, including their column values.

**Request:**
```
GET http://{host}/{database}/api/data/collections/name/{name}?{parameters}
GET http://{host}/{database}/api/data/collections/unid/{unid}?{parameters}
```

**Parameters:**

#### Pagination

| Parameter | Description |
|---|---|
| `start={n}` | Starting entry index (0-based, default: `0`) |
| `count={n}` | Number of entries to return |
| `si={n}` | Alternative to `start` |
| `ps={n}` | Alternative to `count` (page size) |
| `page={n}` | Page number (used with `ps`) |
| `entrycount=false` | Suppresses the `Content-Range` response header (performance optimization) |

> Use `start` + `count` together, **or** `si` + `ps` + `page` together.

#### Filtering

| Parameter | Description |
|---|---|
| `search={query}` | Returns only entries matching a full-text query |
| `searchmaxdocs={n}` | Limits the number of full-text search results |
| `category={string}` | Returns only entries in the specified category |
| `parentid={unid}` | Returns only entries that are descendants of the specified document |
| `expandlevel={n}` | Returns only entries at the specified indent level or higher |

#### Sorting & Key Lookup

| Parameter | Description |
|---|---|
| `sortcolumn={columnname}` | Returns entries sorted by the specified column |
| `sortorder=ascending` | Sorts in ascending order (default). Pair with `sortcolumn` |
| `sortorder=descending` | Sorts in descending order. Pair with `sortcolumn`. The column must have "Click on column header to sort" set to `Both` |
| `startkeys={string}` | Returns entries starting at the specified key value. Pair with `sortcolumn` |
| `keys={string}` | Returns entries whose initial characters match the key. Pair with `sortcolumn` |
| `keysexactmatch=true` | Returns only entries that exactly match `keys`. Pair with `keys` |

**Example:** `?sortcolumn=Title&sortorder=ascending&keys=Document001`

#### Output

| Parameter | Description |
|---|---|
| `compact=false` | Does not compact JSON output |
| `systemcolumns={hex}` | Controls which system properties (`@`-prefixed) are included in the response. See [systemcolumns](#the-systemcolumns-parameter) below |

#### The `systemcolumns` Parameter

By default the response includes all system properties. You can control exactly which system properties are returned by passing a **bitmask** as a hexadecimal value.

Each bit corresponds to one system property:

| Bit (hex) | Decimal | System property |
|---|---|---|
| `0x001` | 1 | `@noteid` |
| `0x002` | 2 | `@unid` |
| `0x004` | 4 | `@position` |
| `0x008` | 8 | `@read` |
| `0x010` | 16 | `@siblings` |
| `0x020` | 32 | `@descendants` |
| `0x040` | 64 | `@children` |
| `0x080` | 128 | `@indent` |
| `0x100` | 256 | `@form` |
| `0x200` | 512 | `@category` |
| `0x400` | 1024 | `@response` |
| `0x800` | 2048 | `@href` |

To request multiple properties, add their values together and pass the result as a hex string.

**Example — requesting only `@unid`, `@position`, and `@read`:**

```
0x002 + 0x004 + 0x008 = 0x00E  →  systemcolumns=0xe
```

```
GET http://server.example.com/XPagesExt.nsf/api/data/collections/name/AllContacts?systemcolumns=0xe
```

**How to build the value programmatically** (JavaScript example):

```js
// Define which system columns you want in the response
const options = {
  noteid:      false,
  unid:        true,
  position:    true,
  read:        true,
  siblings:    false,
  descendants: false,
  children:    false,
  indent:      false,
  form:        false,
  category:    false,
  response:    false,
  href:        false,
};

// Each flag maps to a specific bit in the bitmask
const SYSTEM_COLUMN_BITS = {
  noteid:      0x001,
  unid:        0x002,
  position:    0x004,
  read:        0x008,
  siblings:    0x010,
  descendants: 0x020,
  children:    0x040,
  indent:      0x080,
  form:        0x100,
  category:    0x200,
  response:    0x400,
  href:        0x800,
};

// Sum the bits for all enabled options
const bitmask = Object.entries(SYSTEM_COLUMN_BITS)
  .filter(([key]) => options[key])
  .reduce((sum, [, bit]) => sum + bit, 0);

// Format as a hex string for the query parameter
const systemcolumns = '0x' + bitmask.toString(16); // e.g. "0xe"
```

---

**Response:** `200 OK` — array of view entry objects. The response also includes a `Content-Range` header (unless suppressed with `entrycount=false`).

#### The `Content-Range` Response Header

The `Content-Range` header describes the slice of results returned and the total number of entries in the view. Its format is:

```
items {start}-{end}/{total}
```

For example:

```
Content-Range: items 0-9/102
```

This means:
- `0-9` — the returned entries span index 0 through 9 (i.e., the **first 10 entries**, since indexing is 0-based)
- `102` — the view contains **102 entries in total** (1-based count)

> **Default page size:** If no `count` or `ps` parameter is specified, **10 entries** are returned per request.

> **Maximum entries per request:** The server imposes a cap on how many entries can be returned in a single call. This limit can be raised via the `notes.ini` server variable:
> ```
> DataServiceMaxViewEntries=1000
> ```

**Parsing the header** (JavaScript example):

```js
/**
 * Parses the Content-Range response header returned by DAS view entry requests.
 *
 * Header format:  "items {startIndex}-{endIndex}/{totalCount}"
 * Example value:  "items 0-9/102"
 *
 * startIndex and endIndex are 0-based. We add 1 to convert them to
 * human-readable 1-based values (e.g. "showing items 1–10 of 102").
 * totalCount is already a plain count (not an index), so no conversion needed.
 *
 * @param   {string} header  The raw Content-Range header value.
 * @returns {{ from_item: number, to_item: number, items: number }}
 */
function parseContentRange(header) {
  const match = header.match(/^[a-z]+ (\d+)-(\d+)\/(\d+)$/);
  if (!match) throw new Error(`Unexpected Content-Range format: "${header}"`);

  const [, startIndex, endIndex, totalCount] = match;

  return {
    from_item: 1 + parseInt(startIndex, 10),  // 0-based → 1-based
    to_item:   1 + parseInt(endIndex,   10),  // 0-based → 1-based
    items:         parseInt(totalCount, 10),  // plain count, no conversion
  };
}

// parseContentRange("items 0-9/102")
// → { from_item: 1, to_item: 10, items: 102 }
//   meaning: "showing items 1–10 of 102"
```


| Property | Description |
|---|---|
| `@href` | URL for this entry |
| `@link` | Object with `rel` (type) and `href` (URL to the underlying document) |
| `@entryid` | Position in view + UNID, e.g. `"1-5D006566E919779E..."` |
| `@unid` | Universal ID of the associated document (empty for categories/totals) |
| `@noteid` | Note ID of the associated document (empty for categories/totals) |
| `@position` | Position of the entry in the view |
| `@read` | `true` if the entry is marked read for the current user |
| `@siblings` | Number of sibling entries |
| `@indent` | Indent level of the entry |
| `@descendants` | Number of descendants |
| `@children` | Number of children |
| `@category` | `true` if the entry is a category |
| `@response` | `true` if the entry is a response document |
| `@deleted` | `true` if the entry is marked for deletion |
| `@form` | The form the entry's document is based on |
| `{columnname}` | Value of each named column |

**Example:**
```
GET http://server.example.com/XPagesExt.nsf/api/data/collections/name/AllContacts?start=0&count=2
```

```json
[
  {
    "@href": "http://server.example.com/XPagesExt.nsf/api/data/collections/name/AllContacts/unid/5D006566E919779E852578B7004A6019",
    "@link": {
      "rel": "document",
      "href": "http://server.example.com/XPagesExt.nsf/api/data/documents/unid/5D006566E919779E852578B7004A6019"
    },
    "@entryid": "1-5D006566E919779E852578B7004A6019",
    "@unid": "5D006566E919779E852578B7004A6019",
    "@noteid": "906",
    "@position": "1",
    "@siblings": 5,
    "@form": "Contact",
    "FirstName": "Barney",
    "LastName": "Bloomberg",
    "City": "New York City"
  }
]
```

---

### View/Folder Entries POST

Creates a new document in the database, but **limits the stored fields** to those that appear as column values in the specified view or folder. Any fields not present as columns are ignored.

To create a document with unrestricted fields, use [Document Collection POST](#document-collection-post) instead.

**Request:**
```
POST http://{host}/{database}/api/data/collections/name/{name}?{parameters}
POST http://{host}/{database}/api/data/collections/unid/{unid}?{parameters}
```

**Parameters:**

| Parameter | Description |
|---|---|
| `form={name}` | Associates a Domino form with the document |
| `computewithform=true` | Runs form validation formulas against the data (requires `form`) |

**Request body:** JSON object with field names and values.

**Response:** `201 Created` — `Location` header contains the URL of the new document.

**Example:**
```
POST http://server.example.com/XPagesExt.nsf/api/data/collections/name/AllContacts?form=Contact
Content-Type: application/json
Accept: application/json

{"FirstName": "New", "LastName": "Guy", "City": "Unknown"}
```

---

### View/Folder Entries PUT

Adds or removes documents from a **folder** (not applicable to views).

**Request:**
```
PUT http://{host}/{database}/api/data/collections/name/{name}
PUT http://{host}/{database}/api/data/collections/unid/{unid}
```

**Request body:** JSON object with `add` and/or `remove` arrays of document UNIDs.

| Property | Description |
|---|---|
| `add` | Array of document UNIDs to add to the folder |
| `remove` | Array of document UNIDs to remove from the folder |

**Response:** `200 OK` on full success. `400 Bad Request` if some operations fail (good operations are still applied; the error indicates only the failed ones).

**Examples:**

Add two documents to a folder:
```
PUT http://server.example.com/XPagesExt.nsf/api/data/collections/name/Folder1
Content-Type: application/json
Accept: application/json

{"add": ["D73CD922E372C494852578B600584F03", "D1D1114365B55618852578B700499AFD"]}
```

Remove a document from a folder:
```json
{"remove": ["D73CD922E372C494852578B600584F03"]}
```

---

### View/Folder Entry DELETE

Deletes a document from the database via its view/folder entry.

**Request:**
```
DELETE http://{host}/{database}/api/data/collections/name/{name}/unid/{docunid}
DELETE http://{host}/{database}/api/data/collections/unid/{unid}/unid/{docunid}
```

**Response:** `200 OK`

**Example:**
```
DELETE http://server.example.com/XPagesExt.nsf/api/data/collections/name/AllContacts/unid/D73CD922E372C494852578B600584F03
```

---

### View/Folder Entry PUT

Updates a document via its view/folder entry. Items not specified in the request body are left unchanged.

**Request:**
```
PUT http://{host}/{database}/api/data/collections/name/{name}/unid/{docunid}?{parameters}
PUT http://{host}/{database}/api/data/collections/unid/{unid}/unid/{docunid}?{parameters}
```

**Parameters:**

| Parameter | Description |
|---|---|
| `computewithform=true` | Runs form validation formulas after updating |

**Request body:** JSON object with the fields to update.

**Response:** `200 OK`

**Example:**
```
PUT http://server.example.com/XPagesExt.nsf/api/data/collections/name/AllContacts/unid/D73CD922E372C494852578B600584F03
Content-Type: application/json
Accept: application/json

{"FirstName": "Mary", "LastName": "MacBrown", "City": "Milngavie"}
```

---

## Programming Examples

All examples use the browser `fetch` API with `async/await`. Set `Content-Type` and `Accept` headers to `application/json` on every request.

### GET Request

Fetch a single document by UNID:

```js
const res = await fetch('/Sales/CRM.nsf/api/data/documents/unid/5D006566E919779E852578B7004A6019', {
  headers: { 'Accept': 'application/json' },
});
const document = await res.json();
```

---

### POST Request

Create a new document. The URL of the created document is returned in the `Location` response header:

```js
const res = await fetch('/Sales/CRM.nsf/api/data/documents?form=Contact', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    'Accept': 'application/json',
  },
  body: JSON.stringify({ FirstName: 'Mary', LastName: 'MacBrown', City: 'Glasgow' }),
});
const newDocumentUrl = res.headers.get('Location');
```

---

### PATCH Request

Update selected fields on an existing document. Fields not included in the body are left unchanged.

Since `fetch` supports PATCH natively, no method-override header is needed:

```js
await fetch('/Sales/CRM.nsf/api/data/documents/unid/5D006566E919779E852578B7004A6019', {
  method: 'PATCH',
  headers: {
    'Content-Type': 'application/json',
    'Accept': 'application/json',
  },
  body: JSON.stringify({ City: 'Milngavie' }),
});
```

---

### DELETE Request

```js
await fetch('/Sales/CRM.nsf/api/data/documents/unid/5D006566E919779E852578B7004A6019', {
  method: 'DELETE',
  headers: { 'Accept': 'application/json' },
});
```

---

### Loading a Full View (Paginated)

The DAS view entries endpoint returns a page of results at a time. The `Content-Range` response header tells you which slice was returned and how many entries the view contains in total, so you can loop until all entries have been fetched.

```js
/**
 * Parses the Content-Range response header.
 *
 * Format:  "items {startIndex}-{endIndex}/{totalCount}"
 * Example: "items 0-49/102"
 *
 * startIndex and endIndex are 0-based; we keep them that way here
 * so that the next page start can be calculated as (to + 1) directly.
 */
function parseContentRange(header) {
  const [, from, to, total] = header.match(/^[a-z]+ (\d+)-(\d+)\/(\d+)$/);
  return {
    from:  parseInt(from,  10),
    to:    parseInt(to,    10),
    total: parseInt(total, 10),
  };
}

const loadActivities = async () => {
  const url      = '/Sales/CRM.nsf/api/data/collections/name/Activities';
  const pageSize = 50;

  let start        = 0;
  let range        = null;
  let allActivities = [];

  do {
    const res = await fetch(`${url}?count=${pageSize}&start=${start}`, {
      headers: { 'Accept': 'application/json' },
    });

    const page = await res.json();
    allActivities.push(...page);

    range = parseContentRange(res.headers.get('content-range'));
    start = range.to + 1;
  } while (range.to + 1 < range.total);

  return allActivities;
};
```

The loop continues as long as the last received index (`range.to`) has not yet reached the total entry count. Each iteration advances `start` to the entry immediately after the last one received.

---

## Troubleshooting

| HTTP Status | Meaning | Common Causes & Solutions |
|---|---|---|
| `400 Bad Request` | Invalid request | Bad URL parameter (e.g., `page=x`), malformed JSON body, or attempt to create/update attachments. Check the response body for details. |
| `401 Unauthorized` | Authentication failed | No credentials provided for a protected resource, or the authenticated user has insufficient ACL access. Supply credentials or update the database ACL. |
| `403 Forbidden` | Access denied | DAS is disabled at the server, database, or view level. See [Enabling DAS on a Server](#enabling-das-on-a-server) and [Enabling DAS on a Database](#enabling-das-on-a-database). |
| `404 Not Found` | Resource not found | Malformed URI (e.g., `collection` instead of `collections`, or a name used where a UNID is expected). Also check that the DAS OSGI plugins are active. |
| `500 Internal Server Error` | Server-side failure | Software defect. Report to IBM/HCL. |

### Verifying OSGI Plugins (for 404 errors)

If the URI looks correct but you still get 404, verify the DAS plugins are running. From the Domino server console:

```
> tell http osgi ss com.ibm.domino
> tell http osgi ss com.ibm.wink
```

The output should include all three of the following plugins:

```
com.ibm.domino.das_8.5.3.yyyymmdd-hhmm
com.ibm.domino.services_8.5.3.yyyymmdd-hhmm
com.ibm.wink_8.5.3.yyyymmdd-hhmm
```

If they are missing, re-install the OSGI files (see [Installing OSGI Files](#installing-osgi-files-release-853-only)). If multiple versions exist, delete the older ones.

### Verifying the HTTP Task (for connection errors)

If you receive `Error: Could not connect to server`, confirm the HTTP task is running:

```
> show tasks
```

You should see:

```
HTTP Server    Listen for connect requests on TCP Port:80
```

---

## Notices

### IBM Copyright Notice

© Copyright IBM Corporation 1993, 2011. All rights reserved.

This information was developed for products and services offered in the U.S.A. IBM may not offer the products, services, or features discussed in this document in other countries.

IBM may have patents or pending patent applications covering subject matter described in this document. The furnishing of this document does not grant you any license to these patents.

THE INFORMATION CONTAINED IN THIS DOCUMENTATION IS PROVIDED FOR INFORMATIONAL PURPOSES ONLY. WHILE EFFORTS WERE MADE TO VERIFY THE COMPLETENESS AND ACCURACY OF THE INFORMATION CONTAINED IN THIS DOCUMENTATION, IT IS PROVIDED "AS IS" WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED. IN ADDITION, THIS INFORMATION IS BASED ON IBM'S CURRENT PRODUCT PLANS AND STRATEGY, WHICH ARE SUBJECT TO CHANGE BY IBM WITHOUT NOTICE. IBM SHALL NOT BE RESPONSIBLE FOR ANY DAMAGES ARISING OUT OF THE USE OF, OR OTHERWISE RELATED TO, THIS DOCUMENTATION OR ANY OTHER DOCUMENTATION. NOTHING CONTAINED IN THIS DOCUMENTATION IS INTENDED TO, NOR SHALL HAVE THE EFFECT OF, CREATING ANY WARRANTIES OR REPRESENTATIONS FROM IBM (OR ITS SUPPLIERS OR LICENSORS), OR ALTERING THE TERMS AND CONDITIONS OF THE APPLICABLE LICENSE AGREEMENT GOVERNING THE USE OF IBM SOFTWARE.

IBM, the IBM logo, ibm.com, Lotus, Lotus Notes, and Domino are trademarks or registered trademarks of International Business Machines Corporation in the United States, other countries, or both. A current list of IBM trademarks is available on the Web at [Copyright and trademark information](https://www.ibm.com/legal/copytrade.shtml).

Java and all Java-based trademarks and logos are trademarks or registered trademarks of Oracle and/or its affiliates. Other company, product, or service names may be trademarks or service marks of others.

---

## Copyright and Credits

Original documentation © IBM/HCL. All rights reserved.

This repository contains a Markdown conversion of the original material, with additional notes, clarifications, and modern JavaScript examples.

© 2026 Massimo Nadalin - Devangarde. Formatting, supplemental content, and examples in this repository are provided as a developer reference for the IBM/HCL Domino Data Service REST API. No ownership of the original IBM/HCL content is claimed.

---

## Informational Use Disclaimer

This repository is distributed for informational purposes only. It is based on publicly available IBM documentation and practical implementation experience.

The author makes no representations or warranties, express or implied, regarding the accuracy, completeness, or fitness for a particular purpose of the information provided here. The author shall not be liable for any errors, omissions, or any outcomes resulting from the use of this material. Users are responsible for verifying the information before applying it in a production environment.

Nothing in this repository constitutes professional, legal, or technical advice. References to third-party products, services, or documentation are provided for convenience only and do not imply endorsement.
