const prefixInput = document.getElementById("prefixInput");
const suggestionList = document.getElementById("suggestionList");
const trieMeta = document.getElementById("trieMeta");
const newCityInput = document.getElementById("newCityInput");
const addCityBtn = document.getElementById("addCityBtn");
const insertStatus = document.getElementById("insertStatus");

const fromSelect = document.getElementById("fromSelect");
const toSelect = document.getElementById("toSelect");
const findRouteBtn = document.getElementById("findRouteBtn");
const routeOutput = document.getElementById("routeOutput");

const cacheStats = document.getElementById("cacheStats");
const cacheSlots = document.getElementById("cacheSlots");

async function fetchSuggestions(query) {
  const res = await fetch(`/api/suggest?q=${encodeURIComponent(query)}`);
  const data = await res.json();
  trieMeta.textContent = `Query time: ${data.timeMicros} µs | Matches: ${data.suggestions.length}`;
  suggestionList.innerHTML = data.suggestions
    .map((city) => `<li>${city}</li>`)
    .join("");
}

prefixInput.addEventListener("input", (e) => {
  fetchSuggestions(e.target.value);
});

addCityBtn.addEventListener("click", async () => {
  const name = newCityInput.value.trim();
  if (!name) return;
  const res = await fetch(`/api/add-city?name=${encodeURIComponent(name)}`);
  const data = await res.json();
  if (data.status === "inserted") {
    insertStatus.textContent = `Inserted "${data.city}" into Trie.`;
    newCityInput.value = "";
    fetchSuggestions(prefixInput.value);
  }
});

async function refreshCacheView() {
  const res = await fetch("/api/cache");
  const data = await res.json();
  cacheStats.textContent = `Capacity: ${data.capacity} | Hits: ${data.hits} | Misses: ${data.misses}`;
  if (data.keys.length === 0) {
    cacheSlots.innerHTML = `<div class="meta">Cache is currently empty.</div>`;
    return;
  }
  cacheSlots.innerHTML = data.keys
    .map((key, index) => {
      const label = index === 0 ? "MRU (Most Recent)" : index === data.keys.length - 1 ? "LRU (Next Eviction)" : `Slot #${index + 1}`;
      return `<div class="cache-slot"><small>${label}</small><strong>${key}</strong></div>`;
    })
    .join("");
}

findRouteBtn.addEventListener("click", async () => {
  const from = fromSelect.value;
  const to = toSelect.value;
  const res = await fetch(`/api/route?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`);
  const data = await res.json();

  if (data.totalCost < 0) {
    routeOutput.innerHTML = `No route available between <strong>${from}</strong> and <strong>${to}</strong>.`;
  } else {
    const sourceTag = data.cacheHit
      ? `<span style="color:#34d399;font-weight:700;">CACHE HIT (O(1))</span>`
      : `<span style="color:#38bdf8;font-weight:700;">DIJKSTRA COMPUTED</span>`;
    routeOutput.innerHTML = `
      <div>${sourceTag} • Latency: <strong>${data.timeMicros} µs</strong></div>
      <div style="margin-top:6px;">Shortest Path: <strong>${data.path.join(" → ")}</strong></div>
      <div style="margin-top:4px;">Total Distance: <strong>${data.totalCost} km</strong></div>
    `;
  }
  refreshCacheView();
});

fetchSuggestions("");
refreshCacheView();
