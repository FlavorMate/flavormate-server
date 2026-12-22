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

## `recipe.json`

```json
{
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
        { "index": 0, "label": "500 gram flour", "nutrition": { "energyKcal": 340 } },
        { "index": 1, "label": "2 eggs" }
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
  "url": "https://example.org/pancakes"
}
```

| Field                              | Required | Value                                                                               |
|------------------------------------|----------|-------------------------------------------------------------------------------------|
| `language`                         | Yes      | `de` or `en`. Decides how units and numbers are read                                |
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

- Every group, ingredient and instruction needs an `index`, which decides the order.
- Ingredients are **plain text** with amount, unit and name. See [Ingredients](import-export.md#ingredients) for how they
  are read.
- `nutrition` is optional and takes the [same fields as the API](../api/models.md#recipe). With an `openFoodFactsId` the
  values are per 100 gram, otherwise they belong to the whole amount of the ingredient.
- Unknown fields are ignored.

## If the import fails

The answer names the first problem in `attributeName`, for example `ingredientGroups[0].ingredients[1].index` for a
missing `index`. If one recipe has an error, none of the ZIP file is imported.

`Invalid zip file structure` means that `recipe.json` is not in a folder of its own.
