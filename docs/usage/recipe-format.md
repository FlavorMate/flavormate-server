# The FlavorMate file format

FlavorMate's own format is made for moving recipes between servers. It is also the easiest target if you want to convert
recipes from another app: write one JSON file per recipe, zip them and import the result.

## ZIP file

```text
recipes.zip
├── Pancakes/
│   ├── recipe.json
│   └── files/
│       ├── 1.jpg
│       └── 2.jpg
└── Tomato soup/
    └── recipe.json
```

- Every recipe has its **own folder**. The name of the folder does not matter.
- The folders are at the top of the ZIP file or together in one parent folder.
- `files` is optional and contains only images. JPEG, PNG and WebP work, like
  [other formats](../administration/troubleshooting.md#images) that ImageMagick can read.
- The names of the images decide their order: first numbers such as `1.jpg` and `10.jpg`, then all others by name.

## `recipe.json`

```json
{
  "version": 2,
  "language": "en",
  "label": "Pancakes",
  "description": "Thin ones.",
  "course": "MainDish",
  "diet": "Vegetarian",
  "prepTime": "PT10M",
  "cookTime": "PT20M",
  "restTime": "PT0S",
  "serving": { "amount": 2, "label": "portions" },
  "ingredientGroups": [
    {
      "index": 0,
      "label": "Dough",
      "ingredients": [
        { "index": 0, "amount": 500, "unit": "gram", "label": "flour", "nutrition": { "energyKcal": 1700 } },
        { "index": 1, "amount": 2, "label": "eggs" }
      ]
    }
  ],
  "instructionGroups": [
    {
      "index": 0,
      "instructions": [
        { "index": 0, "label": "Mix everything." },
        { "index": 1, "label": "Fry in a pan." }
      ]
    }
  ],
  "categories": ["Cakes"],
  "tags": ["quick"],
  "url": "https://example.org/pancakes",
  "cover": "2.jpg"
}
```

| Field                              | Required | Value                                                                               |
|------------------------------------|----------|-------------------------------------------------------------------------------------|
| `version`                          | -        | Always `2`. Without it, the file is read like [version 1](#versions)                |
| `language`                         | Yes      | `de` or `en`. Units are searched in this language first                             |
| `label`                            | Yes      | Name of the recipe                                                                  |
| `course`                           | Yes      | `Appetizer`, `MainDish`, `Dessert`, `SideDish`, `Bakery` or `Drink`                 |
| `diet`                             | Yes      | `Meat`, `Fish`, `Vegetarian` or `Vegan`                                             |
| `prepTime`, `cookTime`, `restTime` | Yes      | ISO 8601 durations, `PT0S` for none                                                 |
| `serving`                          | Yes      | `amount` and `label`                                                                |
| `ingredientGroups`                 | Yes      | Groups with `index`, `ingredients` and an optional `label`                          |
| `instructionGroups`                | Yes      | Groups with `index`, `instructions` and an optional `label`                         |
| `categories`                       | Yes      | Names of existing categories, in any language. Others are left out. Can be empty    |
| `tags`                             | Yes      | Any names. Can be empty                                                             |
| `description`, `url`               | -        | Text and address of the original recipe                                             |
| `cover`                            | -        | Name of the image in `files` that is the cover. Without it, the server selects one    |

- Every group, ingredient and instruction needs an `index`, which decides the order.
- An ingredient needs a `label`, its name. `amount` is a number and not negative, `unit` the name of a unit in any language,
  such as `gram`, `g` or `Esslöffel`. Both are optional. A unit the server does not know becomes part of the name.
- `nutrition` is optional and takes the [same fields as the API](../api/models.md#recipe). With an `openFoodFactsId` the
  values are per 100 gram, otherwise they belong to the whole amount of the ingredient.
- Unknown fields are ignored.

## Versions

| `version` | Written by           | Ingredients                                                                       |
|-----------|----------------------|-----------------------------------------------------------------------------------|
| Missing   | Server 6 and older   | `label` is plain text such as `500 gram flour`, see [Ingredients](import-export.md#ingredients) for how it is read |
| `2`       | Server 7             | `amount`, `unit` and `label` are separate                                         |

The server reads both. A file with a higher version was made by a newer server and is rejected with `400`.

!!! warning "Not for servers with version 6"

    Older servers ignore `version`, `amount` and `unit`. They import such a file without an error, but the amounts are
    missing.

## If the import fails

The answer names the first problem in `attributeName`, for example `ingredientGroups[0].ingredients[1].index` for a
missing `index`. If one recipe has an error, none of the ZIP file is imported.

`Invalid zip file structure` means that `recipe.json` is not in a folder of its own.
