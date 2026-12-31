# Recipes, books and stories

This page explains who can see and change what, and how the server chooses the content it shows.

## Who can see and change what

| Content      | Visible to                                                    | Can be changed by    |
|--------------|---------------------------------------------------------------|----------------------|
| Recipe       | Every account                                                 | Its owner and admins |
| Story        | Every account                                                 | Its owner and admins |
| Draft        | Its owner and admins                                          | Its owner and admins |
| Private book | Its owner and admins                                          | Its owner and admins |
| Visible book | Every account                                                 | Its owner and admins |
| Rating       | Every account sees the average and the number of ratings      | Whoever gave it      |

There are no private recipes. Every account on a server can read all of its recipes. Visitors without an account see a
recipe only through a [share link](#share-links).

The newest image of a recipe is its cover, unless its owner chooses another one. The owner also decides the order of the
images.

## Books

A book is a collection of recipes. It can contain recipes of any account. New books are private.

Once a book is visible, other accounts can find and subscribe to it. Subscribed books appear in their list next to their
own. Subscribers can read a book but cannot add recipes to it.

!!! warning "Making a book private removes its subscribers"

    They do not come back when the book becomes visible again. Everybody has to subscribe anew.

The cover of a book is the most recently added cover image of its recipes. If that image or recipe is deleted, the next
one takes its place. The same applies to categories and tags.

## Categories, tags and units

- **Categories** and **units** come with the server, in German and English. The API cannot add or change them.
- **Tags** are free text. They are saved in lower case with hyphens, so `Quick & Easy` becomes `quick-easy`. Tags that no
  recipe uses are deleted every night. Tags without any letter or number are not saved.

## Recipes of the day

For each diet, the server picks one random recipe per day and keeps the last 14 days. The number of days can be
[changed](../configuration/environment.md#general). A recipe is not repeated during that time, unless there are too few
recipes.

A diet includes all stricter ones:

| Diet         | Recipes to choose from                |
|--------------|---------------------------------------|
| `Vegan`      | Vegan                                 |
| `Vegetarian` | Vegetarian and vegan                  |
| `Fish`       | Fish, vegetarian and vegan            |
| `Meat`       | All                                   |

The recipes are picked at midnight and when the server starts. On a new server they therefore appear after the first
night, or after a restart. Random recipes follow the same rules for diets.

## Search

The global search looks for the text anywhere in the name of recipes, books, stories, categories, tags and accounts.
Upper and lower case make no difference. The shortest names come first.

It does not search descriptions, ingredients or instructions. Private books are found only by their owner.

## Share links

With the [Share feature](../configuration/features.md#share), every user can create a public link to every recipe,
including recipes of other users. The link opens a page with the recipe and its images. It shows the current state of the
recipe, not the state at the time it was shared.

The page looks like the recipe in the app. Visitors can change the serving, which also scales
the amounts in the instructions, check off steps, and open the recipe in the app. The page shows the display name of the
owner, but not the username. Ratings and nutrition are only visible in the app.

Each request creates a new link. A link stops working when

- it expires, by default after 1800 days,
- its creator deletes the matching token, see [Share links in the API](../api/models.md#share-links-and-tokens),
- the recipe or the account of its creator is deleted.
