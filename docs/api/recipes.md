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
   Both return the ID of the draft. A recipe has at most one draft: if there already is one, its ID is returned.
2. **Fill it.** Send any number of `PUT /v3/recipe-drafts/{id}` requests with the changed fields.
3. **Add images.** `POST /v3/recipe-drafts/{id}/files` takes a multipart form with the image in the field `file`.
4. **Publish.** `POST /v3/recipe-drafts/{id}` creates or updates the recipe, deletes the draft and returns the ID of the
   recipe.

## Required fields

A draft can be saved with any fields missing, but publishing it needs:

- `label`, `course` and `diet`
- `serving` with `amount` and `label`
- at least one entry in `ingredientGroups` and `instructionGroups`, and a `label` for each ingredient and instruction

Delete ingredient groups without ingredients before publishing.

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

## Ingredients and instructions

Both are lists of groups, and each group contains its rows:

| Field         | Where                       | Value                                                               |
|---------------|-----------------------------|---------------------------------------------------------------------|
| `id`          | Everywhere, required        | A UUID (version 4). The client chooses it for new groups and rows   |
| `label`       | Everywhere                  | Name of the group, ingredient or instruction                        |
| `index`       | Everywhere                  | Position, starting at `0`                                           |
| `delete`      | Everywhere                  | `true` deletes the group or row                                     |
| `ingredients` | `ingredientGroups`          | The ingredients of the group                                        |
| `instructions` | `instructionGroups`        | The instructions of the group                                       |
| `amount`      | Ingredients                 | A number                                                            |
| `unit`        | Ingredients                 | ID of a unit from `GET /v3/units`                                   |
| `nutrition`   | Ingredients                 | `openFoodFactsId` or the values themselves, e.g. `energyKcal` and `fat` |

Send only the groups and rows that change. All others stay as they are. `label`, `amount` and `unit` are cleared with
`null`. `nutrition` is always replaced as a whole.

!!! warning "New groups and rows take two requests"

    A group or row with an unknown ID is created with its `label` only, at the end of its list. All other fields of it
    are ignored, including the rows of a new group. Send them in the next request.

A new group with one ingredient therefore takes three `PUT` requests:

=== "1. Group"

    ```json
    {
      "ingredientGroups": [
        { "id": "5f0c3a52-7c0e-4a53-9a43-0d8f2f3f7a11", "label": "Dough" }
      ]
    }
    ```

=== "2. Ingredient"

    ```json
    {
      "ingredientGroups": [
        {
          "id": "5f0c3a52-7c0e-4a53-9a43-0d8f2f3f7a11",
          "ingredients": [
            { "id": "b1d2c9de-4a0b-4c8e-8f43-3b7a0f0c6e25", "label": "Flour" }
          ]
        }
      ]
    }
    ```

=== "3. Amount and unit"

    ```json
    {
      "ingredientGroups": [
        {
          "id": "5f0c3a52-7c0e-4a53-9a43-0d8f2f3f7a11",
          "ingredients": [
            { "id": "b1d2c9de-4a0b-4c8e-8f43-3b7a0f0c6e25", "amount": 500, "unit": "<id of the unit>" }
          ]
        }
      ]
    }
    ```

## Reading a recipe

`GET /v3/recipes/{id}` returns groups, ingredients and instructions in no particular order. Sort them by `index`. It
contains up to 8 images, `GET /v3/recipes/{id}/files` lists all of them. All fields are listed under
[Recipe](models.md#recipe).

## Stories

Stories work the same way, using `/v3/story-drafts` and `/v3/stories`. They have no files of their own. Publishing a
story needs `label`, `content` and `recipe`.
