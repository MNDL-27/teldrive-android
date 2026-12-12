# 01-01 Summary — Query Domain, Dual-Family Repositories & SettingsStore

**Status:** Implementation complete (CI gate pending on the 01-02 UI integration)
**Owners:** MiniMax-M3.1-Flash (Modern), GLM-5.3-Flash (Legacy), Muse Ember 1.1 Free (SettingsStore); Kimi integration

## Delivered

- `data/model/FileModels.kt` — `SortField {Name, UpdatedAt, Size}`, `DriveCategory` (wire values `archive/audio/document/image/video/other`), immutable `FolderQuery(search, sortField, ascending, categories)` with `isDefault` marking plain browse. Zero imports/generated references.
- `data/repository/FileRepository.kt` — `listFolder(folderId, pageToken, query: FolderQuery = FolderQuery(), profileGeneration)`. Middle default parameter requires named arguments at call sites; parent migrated `DefaultAppContainerTest` and the `StreamDownloaderTest` fake override.
- `ModernFileRepository.kt` — generated `FilesApi.listFiles` mapping: `search`, `sort=FileSort.NAME/UPDATED_AT/SIZE`, `order=SortOrder.ASC/DESC`, and `category`. Default query omits all new params (Phase 4 request unchanged). **Modern category is `CSVParams`** with deterministic ordinal sorting (`category=image,video`) because the spec declares `explode: false`; repeated Modern keys would silently drop later categories. Tests assert CSV.
- `LegacyFileRepository.kt` + `data/remote/LegacyFilesApi.kt` — `query` and `category: List<String>?` params; non-default query uses `operation=find` with `parentId=<id>` or **`parentId=nil` at root (never bare `path=/`)**, sort/order mapped, category repeated (`category=image&category=video`). Empty query keeps Phase 4 `operation=list` + root `path=/` exactly; `searchType` is never sent (text only).
- `core/storage/SettingsStore.kt` — typed DataStore (`StoredSettings` with `theme_mode`/`dynamic_color`), `UserSettings`/`ThemeMode`, atomic setters, corruption reset to defaults, `settings` flow. Two construction entry points (`create` for AppContainer, direct file+scope for tests), with tests proving defaults, persistence across instances, and flow emission order.

## Tests added/extended

- `ModernFileRepositoryTest`: empty-query invariance; search+sort+filter request (CSV category); later pages carry query. All tests end with void assertions.
- `LegacyFileRepositoryTest`: root find uses `parentId=nil` with no `path`; nested find repeated categories + size desc; default keeps `operation=list` root `path=/`.
- `SettingsStoreTest`: fresh defaults, Dark/false round-trip across store instances, settings-flow emission sequence.

## Integration notes

- Modern generated signature was verified by the executing agent (generated `listFiles` uses `CollectionFormats.CSVParams`); research/plan prose was corrected from the initial repeated-keys assumption.
- No local builds/tests were run by agents per `AGENTS.md`; parent applied ktfmt to the completed files and will run the full GitHub CI gate after 01-02 lands.
