# Novel mode

**More -> Switch to novel mode** turns the whole app into a novel reader (Library / Browse / Settings).
**Settings tab -> Switch to comics mode** brings the normal comics app back.

- Browse: Royal Road and NovelFull are built in. Pick a site, search or scroll the popular list, open a novel,
  add it to the library, read chapters.
- Reader: translate button in the top bar (same target language, API key and **delay between requests** as page
  translation: Settings tab -> Translation settings). Translated chapters are cached on the device.
- Several paragraphs are sent in one request, so a chapter needs only a handful of requests.

## Adding a site

Settings tab -> Add a site, then paste a definition. Selectors are CSS selectors (jsoup). Example:

```json
{
  "id": "mysite",
  "name": "My Site",
  "baseUrl": "https://example.com",
  "popularUrl": "https://example.com/popular?page={page}",
  "searchUrl": "https://example.com/search?q={query}&page={page}",
  "listItem": ".novel-item",
  "listLink": "a.title",
  "listTitle": "a.title",
  "listCover": "img",
  "coverAttr": "data-src",
  "detailTitle": "h1",
  "detailCover": ".cover img",
  "detailAuthor": ".author",
  "detailDescription": ".summary",
  "chapterItem": ".chapter-list a",
  "contentSelector": "#chapter-content"
}
```

Optional fields: `idSelector` + `idAttr` + `chapterListUrl` (chapter list loaded from an ajax url that contains `{id}`),
`chapterHrefAttr` (e.g. `value` for `<option>` lists), `chapterReverse` (list is newest first), `removeSelectors`.

Known limits: sites protected by a Cloudflare challenge may not load, chapter lists split over several pages are not
followed, and the built-in selectors can break when a site changes its layout (edit them by re-adding the site with the
same `id`).
