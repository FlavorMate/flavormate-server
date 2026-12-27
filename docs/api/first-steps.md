# First steps with the API

This walkthrough logs in, creates a recipe with an image and reads it again. It uses `curl` and
[`jq`](https://jqlang.org). Run the commands one after the other in the same terminal.

## 1. Log in

```bash
SERVER=https://flavormate.example.com

TOKEN=$(curl -s "$SERVER/v3/auth/login" \
  -H 'Content-Type: application/json' \
  -d '{"username": "admin", "password": "change-me"}' | jq -r .access_token)

curl -s "$SERVER/v3/accounts/self" -H "Authorization: Bearer $TOKEN" | jq .displayName
```

The token is valid for 5 minutes by default. If a later command answers `401`, log in again. A real client
[renews it](index.md#authentication) instead.

## 2. Create a draft

Recipes are never created directly. Start with an empty [draft](recipes.md):

```bash
DRAFT=$(curl -s -X POST "$SERVER/v3/recipe-drafts" -H "Authorization: Bearer $TOKEN")
echo "$DRAFT"
```

## 3. Fill it

A small function saves typing:

```bash
update() {
  curl -s -X PUT "$SERVER/v3/recipe-drafts/$DRAFT" \
    -H "Authorization: Bearer $TOKEN" \
    -H 'Content-Type: application/json' \
    -w 'Status %{http_code}\n' \
    -d "$1"
}

update '{
  "label": "Pancakes",
  "course": "MainDish",
  "diet": "Vegetarian",
  "cookTime": "PT20M",
  "serving": { "amount": 2, "label": "portions" }
}'
```

Every change answers `204`. Ingredients and instructions need several requests, because a new group or row is created with
its `label` only. The client chooses the IDs:

```bash
new_id() { uuidgen | tr 'A-Z' 'a-z'; }
G1=$(new_id); I1=$(new_id); G2=$(new_id); S1=$(new_id)

# Groups
update "{
  \"ingredientGroups\": [{ \"id\": \"$G1\" }],
  \"instructionGroups\": [{ \"id\": \"$G2\" }]
}"

# Rows
update "{
  \"ingredientGroups\": [{
    \"id\": \"$G1\",
    \"ingredients\": [{ \"id\": \"$I1\", \"label\": \"Flour\" }]
  }],
  \"instructionGroups\": [{
    \"id\": \"$G2\",
    \"instructions\": [{ \"id\": \"$S1\", \"label\": \"Mix and fry.\" }]
  }]
}"

# Amount and unit of the ingredient
UNIT=$(curl -s "$SERVER/v3/units?language=en&pageSize=0" \
  -H "Authorization: Bearer $TOKEN" \
  | jq -r '.data[] | select(.labelSg == "gram") | .id')
update "{
  \"ingredientGroups\": [{
    \"id\": \"$G1\",
    \"ingredients\": [{ \"id\": \"$I1\", \"amount\": 500, \"unit\": \"$UNIT\" }]
  }]
}"
```

## 4. Add an image

```bash
curl -s "$SERVER/v3/recipe-drafts/$DRAFT/files" \
  -H "Authorization: Bearer $TOKEN" \
  -F 'file=@pancakes.jpg'
```

## 5. Publish it

```bash
RECIPE=$(curl -s -X POST "$SERVER/v3/recipe-drafts/$DRAFT" \
  -H "Authorization: Bearer $TOKEN")
echo "$RECIPE"
```

If something is missing, this prints an error that names the incomplete fields, and the draft is kept.

## 6. Read it

```bash
curl -s "$SERVER/v3/recipes/$RECIPE?language=en" -H "Authorization: Bearer $TOKEN" \
  | jq '{label, serving, ingredientGroups}'

curl -s "$SERVER/v3/recipes/$RECIPE/cover?resolution=W640" \
  -H "Authorization: Bearer $TOKEN" -o cover.webp
```

## 7. Clean up

```bash
curl -s -X DELETE "$SERVER/v3/recipes/$RECIPE" -w '%{http_code}\n' \
  -H "Authorization: Bearer $TOKEN"
```

This prints `204`.

## What next?

- [API overview](index.md) covers lists, languages, image sizes and errors.
- [Creating and editing recipes](recipes.md) explains drafts in detail.
- [Endpoints](endpoints.md) lists all requests, [Requests and responses](models.md) all fields.
- Web apps also need their address in
  [`FLAVORMATE_SERVER_CORS_ALLOWED_ORIGINS`](../configuration/environment.md#server).
