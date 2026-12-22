# Import and export plugins

A plugin adds a file format to [import and export](../usage/import-export.md). It is one class in
`extensions/importExport/plugins/`. The server finds it by itself, and it appears in the lists of the API without any
other change.

```mermaid
flowchart LR
  input[File or address] --> plugin1["Plugin: import()"] --> draft[IERecipeDraft] --> db1[Recipe draft]
  db2[Recipe] --> recipe[IERecipe] --> plugin2["Plugin: export()"] --> zip[ZIP file]
```

A plugin works only with `IERecipeDraft` and `IERecipe`. The server converts them from and to the database, so a plugin
never sees an entity and needs no transaction.

## Example

This complete plugin reads and writes text files with the name of the recipe in the first line and one ingredient in each
further line. Only the `import` statements are missing.

```kotlin title="plugins/plainText/IEPluginPlainText.kt"
@ApplicationScoped
class IEPluginPlainText : IEPlugin {
  private val description =
    mapOf(Language.EN to "Recipes as text files", Language.DE to "Rezepte als Textdateien")

  override val metadata =
    IEPluginMetadata(
      id = "plainText",
      name = mapOf(Language.EN to "Plain text", Language.DE to "Klartext"),
      version = "1.0.0",
      author = "Your name",
      import = listOf(IEImportType.FileImport),
      importMimeTypes = listOf("text/plain"),
      importExtensions = listOf("txt"),
      importShortDescription = description,
      importLongDescription = description,
      export = true,
      exportShortDescription = description,
      exportLongDescription = description,
    )

  // First line: name. All other lines: ingredients
  override fun import(
    inputs: List<IEInputSource>,
    workDirectory: Path,
    context: IEPluginContext,
  ): List<IERecipeDraft> = inputs.map { input ->
    if (input !is FileInputSource) throw FBadRequestException("Only files are supported")

    val lines = input.file.readLines().filter { it.isNotBlank() }
    val ingredients =
      lines.drop(1).mapIndexed { index, line ->
        IERecipeDraftIngredientGroupItem(index = index, label = line, nutrition = null)
      }

    IERecipeDraft(
      language = Language.EN,
      label = lines.firstOrNull(),
      description = null,
      cookTime = null,
      prepTime = null,
      restTime = null,
      course = null,
      diet = null,
      serving = IERecipeDraftServing.empty(),
      ingredientGroups = listOf(IERecipeDraftIngredientGroup(null, 0, ingredients)),
      instructionGroups = emptyList(),
      categories = emptyList(),
      tags = emptyList(),
      files = emptyList(),
      url = null,
    )
  }

  override fun export(
    inputs: List<IERecipe>,
    workDirectory: Path,
    context: IEPluginContext,
  ): Path {
    val content = workDirectory.resolve("content").createDirectories()

    for (recipe in inputs) {
      val ingredients = recipe.ingredientGroups.flatMap { it.ingredients }.map { it.label }
      val text = (listOf(recipe.label) + ingredients).joinToString("\n")
      content.resolve("${recipe.id}.txt").writeText(text)
    }

    val zipFile = workDirectory.resolve("export.zip")
    ZipUtils.zipFile(sourceDir = content, zipFile = zipFile)
    return zipFile
  }
}
```

A file with the lines `Bread`, `500 gram flour` and `2 fresh eggs` becomes a draft named "Bread" with 500 gram of flour and
2 fresh eggs.

## Metadata

| Field                                 | Meaning                                                                    |
|---------------------------------------|----------------------------------------------------------------------------|
| `id`                                  | Part of the address, e.g. `/v3/import-export/import/plainText`. Never change it later |
| `import`                              | `FileImport`, `UrlImport` or both. Empty if the plugin only exports        |
| `importMimeTypes`, `importExtensions` | File types the app offers for selection. Extensions without a dot          |
| `export`                              | `false` if the plugin only imports                                         |
| `name` and the descriptions           | Need a text for every `Language`, see below                                |

!!! warning "A missing translation breaks all plugins"

    The server starts, but then answers every request for imports and exports with `500`. The other plugins are affected as
    well, so call `GET /v3/import-export/import?language=en` after a change.

`import()` and `export()` have default implementations, so a plugin overrides only what it supports.

## Import

- **Check the kind of input.** The server passes on files (`FileInputSource`) and addresses (`UrlInputSource`), also those
  the plugin does not support. Reject them with `FBadRequestException`.
- **Load addresses with `DownloadService`.** `downloadFile` accepts only `https`, `downloadPage` also `http`. Both set
  timeouts, limit the size and block [internal addresses](../configuration/features.md#import). They return `null` if
  something goes wrong. Inject it through the constructor, and use no other HTTP client,
  because users could reach the server's network through it.
- **Unpack ZIP files with `ZipUtils.unzipDir` and `context.unzipLimit`.** Otherwise a small file could fill the disk.
- **Read JSON with `context.objectMapper`.**
- **Write temporary files to `workDirectory`.** The server deletes it afterwards.
- **Pass ingredients as text**, such as `500 gram flour`. The server splits them into amount, unit and name, using
  `language`.
- **Leave unknown values `null`.** The user completes the draft before publishing it.
- **Use names for `categories`.** Names that do not exist are left out.
- **`files`** are images in any format ImageMagick can read. The server converts and then deletes them.

If `import()` throws an exception, nothing is imported, not even the other files of the request.

## Export

Write everything to `workDirectory` and return the path of a single ZIP file, for example created with
`ZipUtils.zipFile`. The server delivers it and deletes the folder. The name of the file is passed on.

Recipe names can contain characters that are not allowed in file names. `FileUtils.createExportName(label, id)` returns a
safe name.

## Test it

`ImportExportTest` shows how to test a plugin through the API, `LDJsonRecipeTest` how to test the parsing alone. A test for
each direction and one with an incomplete file are a good start.

Finally, add the plugin to the table in [Import and export](../usage/import-export.md) and to the README.
