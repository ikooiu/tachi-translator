# Novel mode

**More -> Switch to novel mode** turns the whole app into a novel reader. **More (novel mode) -> Switch to comics mode**
brings the normal comics app back.

Novel mode is laid out like the comics app:

- **Library**: cover grid with unread badges, search, filter (unread) and sort (A-Z, last read, date added, unread count).
  Tap the play button on a cover to continue reading. Long press to remove.
- **History**: the chapters you read last, tap to continue.
- **Browse**: list of sources with a **Latest** button. A source opens as a grid with **Popular / Latest** chips and
  search. Novels already in your library are dimmed with a badge. Long press a cover to add it to the library.
- **Novel page**: cover, author, status, description and genre tags, **Add to library** and **Web view** buttons,
  chapter list with unread dot, bookmark and date, pull to refresh, **Start / Resume** button. Long press chapters to
  select, then mark read / unread, bookmark, or mark previous as read. The filter button opens the same
  **Filter / Sort / Display** sheet as the comics chapter list (unread, bookmarked, sort by source / number / upload
  date / name, ascending or descending, show title or chapter number). Settings are remembered per novel.
- **Reader**: translate button in the top bar (same target language, API key and **delay between requests** as page
  translation), bookmark button, font size and theme. A chapter is marked read when you reach its end. Translated
  chapters are cached on the device.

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

Optional fields: `latestUrl` (enables the Latest button), `detailStatus` and `detailGenres` (status text, genre tags),
`chapterRow` + `chapterDate` + `chapterDateAttr` (row that holds the chapter link and its upload date),
`idSelector` + `idAttr` + `chapterListUrl` (chapter list loaded from an ajax url that contains `{id}`),
`chapterHrefAttr` (e.g. `value` for `<option>` lists), `chapterReverse` (list is newest first), `removeSelectors`.

Known limits: sites protected by a Cloudflare challenge may not load, chapter lists split over several pages are not
followed, and the built-in selectors can break when a site changes its layout (edit them by re-adding the site with the
same `id`).
