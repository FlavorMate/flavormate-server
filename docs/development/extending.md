# Adding fields and endpoints

Step by step guides for the two most frequent changes. [Architecture](architecture.md) explains the terms.

## Add a field to recipes

Recipes are edited through [drafts](../api/recipes.md), so a field exists twice and is copied in both directions. The
example adds an optional text `source`. Follow an existing field of the same kind: `url` for optional texts, `course` for
required values.

1. **Database:** add the column to both tables in a new
   [migration](data-model.md#change-the-database).

    ```sql title="V7.1.0_001__add_source.sql"
    ALTER TABLE v3__recipe ADD COLUMN source text;
    ALTER TABLE v3__recipe_draft ADD COLUMN source text;
    ```

2. **Entities:** `RecipeEntity` and `RecipeDraftEntity`.
3. **Responses:** `RecipeDtoFull` and `RecipeDraftDtoFull`, with `null` as default. Add it to `RecipeDtoPreview` only if
   lists need it.
4. **Request:** `RecipeDraftUpdateDto`. Use `Optional<String>?` if the value can be cleared: `null` means "not sent", an
   empty `Optional` means "clear".
5. **Copying.** This is where a field gets lost most easily:

    | From                | To              | Place                                                          |
    |---------------------|-----------------|----------------------------------------------------------------|
    | Request             | Draft           | `updateDraft` in `RecipeDraftMutationService`                   |
    | Draft               | Recipe          | `saveRecipe` in `RecipeDraftMutationService`                    |
    | Recipe              | Draft, to edit  | `RecipeDraftEntityRecipeEntityMapper`                          |
    | Recipe              | Response        | `RecipeDtoFullMapper`                                          |
    | Draft               | Response        | `RecipeDraftDtoFullMapper`                                     |

6. **Required field?** Add it to `requireComplete`, which checks a draft before it is published.

!!! warning "Two mappers with similar names"

    `RecipeDraftEntityRecipeEntityMapper` creates the draft and is needed. `RecipeEntityRecipeDraftEntityMapper` is not
    used anywhere. Publishing copies the fields in `saveRecipe` instead.

A test should publish a draft with the field, edit the recipe and publish it again. That covers every row of the table.

If the field should also be imported, exported or shown on shared pages, continue with:

- `IERecipe`, `IERecipeDraft`, `IERecipeConvertService` and `IERecipeDraftConvertService`
- the importer of **every** plugin, because `IERecipeDraft` has no default values. Pass `null` in plugins that do not
  support the field, otherwise the build fails
- the model and exporter of each plugin that supports it
- `SharedRecipe`, `SharedRecipeMapper` and `templates/share/recipe.html`, plus `recipe.js` if it depends on the serving

!!! danger "Keep old FlavorMate exports readable"

    Make a new field in `IEFlavorMateRecipe` nullable or give it a default value. Otherwise files exported by older versions cannot be imported
    anymore.

## Add an endpoint

1. **Controller:** add the method and its path. Check that the class or the method has a role:

    ```kotlin
    @GET
    @Path("/{id}/notes")
    @RolesAllowed(RoleTypes.USER_VALUE)
    fun getBooksIdNotes(@RestPath id: String, @BeanParam pagination: Pagination) =
      bookIdService.getBooksIdNotes(id = id, pagination = pagination)
    ```

2. **Service:** pass the call on to the query or mutation service. Add `@Transactional` if it writes.
3. **Check access.** The role only proves that somebody is logged in. Whether this account may read or change this object is
   checked in the query or mutation service, before anything is changed. See
   [Authentication](authentication.md#check-access).
4. **Return a DTO**, never an entity. Lists use `PageableDto.fromQuery`.
5. **Sorting:** add the columns to `AllowedSorts`.
6. **Tests:** at least the success, a foreign account (`403`) and an unknown ID (`404`).
7. **Description:** run `ApiDescriptionTest` and [update](testing.md#api-description) `openapi.yaml`. The name of the
   method has to be unique among all controllers, because generated clients use it.
8. **Documentation:** [Endpoints](../api/endpoints.md) and [Requests and responses](../api/models.md).

If the result depends on the language, use a `language` parameter and an `L10nMapper`. Unsupported languages are rejected
before your code runs.
