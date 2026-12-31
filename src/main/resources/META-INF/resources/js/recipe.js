// Scales the recipe and checks off steps, like the app does

const serving = document.querySelector(".serving");
const servingAmount = document.querySelector("#serving-amount");
const defaultAmount = Number(serving.dataset.amount);
let amount = defaultAmount;

const decimals = new Intl.NumberFormat(document.documentElement.lang, {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
  useGrouping: false,
});

// Same format as Double.beautify on the server
function format(value) {
  // 3 * 0.1 is not exactly 0.3
  const rounded = Number(value.toFixed(6));
  return Number.isInteger(rounded) ? String(rounded) : decimals.format(rounded);
}

function update() {
  servingAmount.textContent = format(amount);

  for (const element of document.querySelectorAll("main [data-scale]")) {
    const value = (Number(element.dataset.scale) * amount) / defaultAmount;
    const unit = value === 1 ? element.dataset.one : element.dataset.other;
    element.textContent = [format(value), unit].filter(Boolean).join(" ");
  }
}

// Without an amount, there is nothing to scale by
if (defaultAmount > 0) {
  const [less, more] = serving.querySelectorAll("button");

  less.addEventListener("click", () => {
    if (amount > 1) amount = Math.max(1, amount - 1);
    update();
  });
  more.addEventListener("click", () => {
    amount++;
    update();
  });

  less.hidden = false;
  more.hidden = false;
}

for (const step of document.querySelectorAll(".step")) {
  step.addEventListener("click", () => {
    const isDone = step.getAttribute("aria-pressed") === "true";
    step.setAttribute("aria-pressed", String(!isDone));
  });
}

const header = document.querySelector("body > header");
const updateHeader = () =>
  header.classList.toggle("scrolled", window.scrollY > 0);
window.addEventListener("scroll", updateHeader, { passive: true });
updateHeader();
