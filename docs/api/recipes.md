# Creating and editing recipes

Recipes and stories are never changed directly. A client edits a **draft** and publishes it.

```mermaid
flowchart LR
  new["POST /v3/recipe-drafts"] --> draft[Draft]
  recipe[Recipe] -- "POST /v3/recipes/{id}" --> draft
  draft -- "PUT /v3/recipe-drafts/{id}" --> draft
  draft -- "POST /v3/recipe-drafts/{id}" --> recipe
```

## Steps

1. **Create a draft.** `POST /v3/recipe-drafts` creates an empty one, `POST /v3/recipes/{id}` one from an existing recipe.
   Both return the ID of the draft.
2. **Fill it.** Send any number of `PUT /v3/recipe-drafts/{id}` requests with the changed fields.
3. **Add images.** `POST /v3/recipe-drafts/{id}/files` takes a multipart form with the image in the field `file`.
4. **Publish.** `POST /v3/recipe-drafts/{id}` creates or updates the recipe, deletes the draft and returns the ID of the
   recipe.

## Required fields

A draft can be saved with any fields missing, but publishing it needs:

- `label`, `course` and `diet`
- `serving` with `amount` and `label`
- at least one entry in `ingredientGroups` and `instructionGroups`, and a `label` for each ingredient and instruction

Otherwise the answer is `400`, `message` lists the incomplete fields, and the draft is kept.

## Partial updates

A `PUT` changes only the fields it contains:

| Sent                                | Effect                 |
|-------------------------------------|------------------------|
| Field is missing                    | The value stays as is  |
| Field has a value                   | The value is replaced  |
| `label`, `description` or `url` is `null` | The value is cleared |

The fields are `label`, `description`, `url`, `prepTime`, `cookTime`, `restTime`, `course`, `diet`, `serving`,
`ingredientGroups`, `instructionGroups`, `categories` and `tags`.

- Times are ISO 8601 durations such as `PT45M`.
- `url` must start with `http://` or `https://`. Tracking parameters (`utm_...`) are removed.
- `course` is one of `Appetizer`, `MainDish`, `Dessert`, `SideDish`, `Bakery`, `Drink`.
- `diet` is one of `Meat`, `Fish`, `Vegetarian`, `Vegan`.

```bash
curl -X PUT https://flavormate.example.com/v3/recipe-drafts/<id> \
  -H 'Authorization: Bearer <access_token>' \
  -H 'Content-Type: application/json' \
  -d '{"label": "Pancakes", "cookTime": "PT20M", "course": "Dessert", "diet": "Vegetarian"}'
```

## Stories

Stories work the same way, using `/v3/story-drafts` and `/v3/stories`. They have no files of their own. Publishing a
story needs `label`, `content` and `recipe`.
