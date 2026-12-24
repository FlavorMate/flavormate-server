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
   Both return the ID of the draft. Every account has at most one draft of a recipe: if you already have one, its ID is
   returned.
2. **Fill it.** Send any number of `PUT /v3/recipe-drafts/{id}` requests with the changed fields.
3. **Add images.** `POST /v3/recipe-drafts/{id}/files` takes a multipart form with the image in the field `file`. Then you
   can choose the [cover and the order](#cover-and-order-of-the-images).
4. **Publish.** `POST /v3/recipe-drafts/{id}` creates or updates the recipe, deletes the draft and returns the ID of the
   recipe. A new recipe belongs to the owner of the draft, even if an admin publishes it.

Publishing changes to a recipe answers `403` if the recipe was transferred to somebody else in the meantime.

## Somebody else changed it

The owner and an admin can edit the same recipe at the same time, each in their own draft. If one of them has published
since the other draft was created, publishing the other one answers `409`. The recipe stays as it is, and the draft is kept.

Let the user choose:

- **Publish anyway** with `POST /v3/recipe-drafts/{id}?force=true`. This replaces the whole recipe. Changes and images that
  are missing in the draft are lost.
- **Start again** with `DELETE /v3/recipe-drafts/{id}` and a new draft from `POST /v3/recipes/{id}`.

Drafts that were created before the update to 7.0.0 are published without this check.

## Required fields

A draft can be saved with any fields missing, but publishing it needs:

- `label`, `course` and `diet`
- `serving` with `amount` and `label`
- `prepTime`, `cookTime` or `restTime`. One of them is enough
- at least one entry in `ingredientGroups` and `instructionGroups`, and a `label` for each ingredient and instruction.
  Groups without rows are allowed

Otherwise the answer is `400`, `message` lists the incomplete fields, and the draft is kept.

## Partial updates

A `PUT` changes only the fields it contains:

| Sent                                | Effect                 |
|-------------------------------------|------------------------|
| Field is missing                    | The value stays as is  |
| Field has a value                   | The value is replaced  |
| `label`, `description`, `url` or `cover` is `null` | The value is cleared |

The fields are `label`, `description`, `url`, `prepTime`, `cookTime`, `restTime`, `course`, `diet`, `serving`,
`ingredientGroups`, `instructionGroups`, `categories`, `tags`, `cover` and `files`.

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

Requests at the same time wait for each other, and of two values for the same field, the one processed last stays. The
server does not know which one was sent first. If the order matters, for example while the user drags images, wait for the
answer before sending the next change.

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
| `amount`      | Ingredients                 | A number, not negative                                              |
| `unit`        | Ingredients                 | ID of a unit from `GET /v3/units`. `400` if it is unknown           |
| `nutrition`   | Ingredients                 | `openFoodFactsId` or the values themselves, e.g. `energyKcal` and `fat` |

Send only the groups and rows that change. All others stay as they are. `label`, `amount` and `unit` are cleared with
`null`. `nutrition` is always replaced as a whole.

A group or row with an unknown ID is created. Everything can be sent in one request:

```json
{
  "ingredientGroups": [
    {
      "id": "5f0c3a52-7c0e-4a53-9a43-0d8f2f3f7a11",
      "label": "Dough",
      "ingredients": [
        { "id": "b1d2c9de-4a0b-4c8e-8f43-3b7a0f0c6e25", "label": "Flour", "amount": 500, "unit": "<id of the unit>" }
      ]
    }
  ]
}
```

- **New rows** without an `index` are added at the end. If another row has the same `index`, the new one comes after it.
- **After adding or deleting** groups or rows, the server numbers their list again without gaps. The order stays the
  same.
- **Deleting an unknown ID** changes nothing.

!!! note "Older servers"

    Up to version 6.3.3, new groups and rows are created with their `label` only. Send all other fields, including the
    rows of a new group, in the next request.

## Cover and order of the images

Both are fields of `PUT /v3/recipe-drafts/{id}` and use the IDs from `files` of the draft:

```json
{
  "cover": "f18a6d2b-2a0c-434e-a95d-a0116adb355e",
  "files": [
    "0b5a6f0e-6f3c-4c55-8f0e-6f1f1f0f4b1d",
    "f18a6d2b-2a0c-434e-a95d-a0116adb355e"
  ]
}
```

- **`cover`** is the image shown in lists. It can be at any position. With `null`, the newest image is the cover, also after
  more images are added. This is the default.
- **`files`** is the new order. Images that are missing in the list are not deleted. They keep their order and follow at the
  end, like new uploads.
- An ID that does not belong to the draft answers `400`, and nothing is changed.

Every image has an `index`, its position starting at `0`. The server keeps it without gaps and duplicates, also after images
were added or deleted. `files` is already sorted by it. To change it, send the IDs as shown above.

In a draft, `cover` contains the image only if somebody chose it. A published recipe always contains its current cover. Both
the choice and the order are kept when the recipe is edited again. If the chosen image is deleted, the newest one is the
cover again.

An upload returns the new image with its `id`, `index` and `path`, just as it appears in `files`. Images that are uploaded at
the same time appear in the order in which the server finishes them. To get a certain order, upload them one after the other or send
`files` afterwards.

Publishing gives new images other IDs, so read them from the recipe or the new draft.

## Reading a recipe

`GET /v3/recipes/{id}` returns groups, ingredients and instructions sorted by `index`, and all images in the order
chosen by the user. All fields are listed under [Recipe](models.md#recipe).

!!! note "Older servers"

    Up to version 6.3.3, a recipe contains at most 8 images, and its groups, ingredients and instructions have no particular
    order. Load the images with `GET /v3/recipes/{id}/files` and sort the rest by `index`.

## Stories

Stories work the same way, using `/v3/story-drafts` and `/v3/stories`. They have no files of their own. Publishing a
story needs `label`, `content` and `recipe`, and also answers `409` if [somebody else changed it](#somebody-else-changed-it).
