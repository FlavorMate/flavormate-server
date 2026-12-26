# Import and export

Both directions are [optional features](../configuration/features.md) and handled by plugins.

| Plugin             | ID                   | Import from file | Import from address                    | Export |
|--------------------|----------------------|------------------|----------------------------------------|--------|
| FlavorMate         | `flavormate`         | `.zip`           | Address of a ZIP file                  | Yes    |
| LD+JSON            | `ldJson`             | `.json`, `.jsonld` | Address of a recipe web page         | Yes    |
| Nextcloud Cookbook | `nextcloud_cookbook` | `.zip`           | Share link of the cookbook root folder | Yes    |

**Imports create drafts.** Check each draft and publish it to turn it into a recipe.

**ZIP files are limited in size.** Unpacked, all files of an import together may be twice as large as
[`FLAVORMATE_SERVER_MAX_BODY_SIZE`](../configuration/environment.md#server), so 2 GB by default. Each file and each of its
folders counts 4 KB more. A larger import is answered with `400`. Split it into several ones.

**Downloads are limited, too.** A web page or ZIP file that is larger than `FLAVORMATE_SERVER_MAX_BODY_SIZE` is answered
with `400`. If only an image of a web page is too large or cannot be loaded, the recipe is imported without it.

**Exports are always ZIP files**, also for a single recipe. Files and folders are named after the recipe. Characters that
are not allowed in file names, such as `/`, are replaced with `_`, and long names are cut. The recipe itself keeps its
name.

**Check for `errors.txt`.** If single recipes cannot be exported, the ZIP file contains the others and a file `errors.txt`
with the names of the missing ones. If no recipe can be exported, the answer is `500`.

## Ingredients

LD+JSON and Nextcloud Cookbook store each ingredient as plain text. The import splits it into amount, unit and name:

| Text                      | Amount | Unit     | Name          |
|---------------------------|--------|----------|---------------|
| `1.5 kg potatoes`         | 1.5    | kilogram | potatoes      |
| `1 ½ teaspoon salt`       | 1.5    | teaspoon | salt          |
| `1,5 kg Kartoffeln`       | 1.5    | Kilogramm | Kartoffeln   |
| `2 fresh eggs`            | 2      | -        | fresh eggs    |

Units are recognized in the language of the recipe. If a file does not name its language, the server guesses it from the
instructions. In English recipes, `1,000` means one thousand.

## Nutrition

LD+JSON and Nextcloud Cookbook exports, [Bring!](../configuration/features.md#bring) and shared recipes contain the
nutrition of the whole recipe, the sum of all ingredients:

- Values of Open Food Facts are converted from 100 gram to the amount of the ingredient. Ingredients whose unit cannot be
  converted to grams, such as pieces or milliliters, are left out of the sum.
- Values entered by hand belong to the whole amount of the ingredient.
- A value that no ingredient has is left out.

Imports in these formats do not read nutrition values.

## FlavorMate

FlavorMate's own format, meant for moving recipes between FlavorMate servers without losses. The ZIP file has one folder per recipe with
a `recipe.json` and a `files` folder containing its images. [The FlavorMate file format](recipe-format.md) describes all
fields, so you can also create such files yourself.

## LD+JSON

The [Schema.org recipe format](https://schema.org/Recipe), which most recipe websites embed in their pages. Use it to
import a recipe by its web address. Exports contain one JSON file per recipe and no image files.

An imported file must contain a single recipe object. A web page may contain other objects as well, the first recipe is
imported. These rules apply to files and web pages, values that do not follow them are left out:

| Field                | Accepted                                                                            |
|----------------------|-------------------------------------------------------------------------------------|
| `recipeInstructions` | Text, or `HowToStep` with a `text`, directions or a `name`. Each `HowToSection` becomes a group |
| `prepTime`, `cookTime` | ISO 8601 durations with weeks, days, hours, minutes and seconds, such as `PT45M`  |
| `recipeYield`        | A text with a number, such as `4 servings` or `Serves 4`. `4-6 servings` becomes 4  |
| `suitableForDiet`    | `https://schema.org/VeganDiet` and `https://schema.org/VegetarianDiet`, also with `http` or only the name |
| `inLanguage`         | `de` or `en`, also with a region such as `de-DE`                                    |
| `image`              | Addresses starting with `https://`. On web pages, also a reference (`@id`) to an image elsewhere on the page |
| `recipeCategory`     | Names of existing categories. Others are left out                                   |

Rest time and course are not part of the format. Fill them in before publishing the draft.

## Nextcloud Cookbook

The format of the [Nextcloud Cookbook app](https://apps.nextcloud.com/apps/cookbook). Upload a ZIP file of the
cookbook's root folder or paste a share link to that folder. This format has a single image per recipe, so an export
contains only the cover.
