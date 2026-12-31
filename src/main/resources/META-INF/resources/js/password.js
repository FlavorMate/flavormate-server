// Shows which requirements the password meets. Without this script, the browser checks the pattern

const form = document.querySelector("form");
const field = form.querySelector(".field");
const input = form.querySelector("#password");
const reveal = form.querySelector(".reveal");
const list = form.querySelector(".rules");
const rules = [...list.querySelectorAll("li")];

function check() {
  for (const rule of rules) {
    const met = new RegExp(rule.dataset.rule).test(input.value);
    const icon = rule.querySelector("svg");

    rule.classList.toggle("met", met);
    icon.querySelector("use").setAttribute("href", met ? "#met" : "#unmet");
    icon.setAttribute("aria-hidden", String(!met));
  }

  return rules.every((rule) => rule.classList.contains("met"));
}

form.noValidate = true;
reveal.hidden = false;

input.addEventListener("input", () => {
  if (check()) field.classList.remove("invalid");
});

reveal.addEventListener("click", () => {
  const visible = input.type === "password";
  input.type = visible ? "text" : "password";
  reveal.setAttribute("aria-pressed", String(visible));
});

form.addEventListener("submit", (event) => {
  if (check()) return;

  event.preventDefault();
  list.classList.add("checked");
  field.classList.add("invalid");
  input.focus();
});

// Browsers may fill in the field again after going back
check();
