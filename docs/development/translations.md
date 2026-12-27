# Translations

The server contains texts in three places. The texts of the app are in the app's own repository.

| Texts                                         | Where                                            |
|-----------------------------------------------|--------------------------------------------------|
| Emails and web pages, such as shared recipes  | `src/main/resources/messages/`                   |
| Categories, category groups and units         | The database, filled by migrations               |
| Names and descriptions of plugins             | The metadata of each [plugin](plugins.md)        |

Emails and pages are shown in the first language of the request's `Accept-Language` header that the server supports, and
in English if there is none. The API uses the [`language` parameter](../api/index.md#language) instead.

Error messages of the API are always in English.

## Change a text

Edit it in `msg.properties` (English) or `msg_de.properties` (German). `{input}` stands for a value the server inserts and
has to stay.

## Add a text

1. Declare it in `AppMessages.kt`:

    ```kotlin
    fun recipe_authorTitle(): String
    ```

2. Add it to **all** files in `messages/`:

    ```properties title="msg.properties"
    recipe_authorTitle=Author
    ```

    ```properties title="msg_de.properties"
    recipe_authorTitle=Autor
    ```

3. Use it in a template with `{msg:recipe_authorTitle}`, or in Kotlin with
   `templateService.getMessage { it.recipe_authorTitle() }`.

The build fails if a text is missing or not declared:

| Error of the build                                            | Cause                                         |
|---------------------------------------------------------------|-----------------------------------------------|
| `Message template for key [...] is missing for default locale` | The text is missing in `msg.properties`      |
| `Message bundle method ...() not found`                       | The text is not declared in `AppMessages.kt`  |
| `"messageAnnotation" is null`                                 | The text is missing in another language, e.g. in `msg_de.properties` |

## Add a language

1. Add it to `Language.kt`, for example `FR("fr")`.
2. Create `messages/msg_fr.properties` with all texts.
3. Add the texts to the metadata of all plugins. While one is missing, all imports and exports answer `500`.
4. Write a [migration](data-model.md#change-the-database) that inserts the names of **every** category, category group and
   unit into `v3__category__l10n`, `v3__category_group__l10n` and `v3__unit_l10n`. `V6.2.0_002__update_categories_i18n.sql`
   is an example. If the name of a category or group is missing, the list of category groups and every recipe in that
   category answer `500`. Missing units are only not listed.
5. Check how numbers are written. Imports read `1,000` as one thousand only in English, see `parseAmount` in
   `IERecipeDraftConvertService.kt`.
6. Add the language wherever this documentation says "`de` and `en`".

Imports detect the language of a recipe with Apache Tika, which must support the new language, too.
