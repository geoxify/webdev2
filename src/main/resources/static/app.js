const API_BASE = window.APP_CONFIG?.API_BASE ?? "http://localhost:8080";

const state = {
  page: 0,
  size: 5,
  sort: "id,asc",
  species: "",
  selectedPetId: null,
  selectedOwnerId: null
};

async function apiGet(path) {
  let response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method: "GET",
      headers: { Accept: "application/json" }
    });
  } catch (networkError) {
    throw new Error(
      `Unable to reach API at ${API_BASE || window.location.origin}. Check that the Spring Boot server is running.`
    );
  }

  let payload = null;
  const contentType = response.headers.get("content-type") || "";
  if (contentType.includes("application/json")) {
    payload = await response.json();
  }

  if (!response.ok) {
    const serverMessage = payload && payload.message ? payload.message : `Request failed (${response.status})`;
    const err = new Error(serverMessage);
    err.status = response.status;
    throw err;
  }

  return payload;
}

function setBanner(element, message, variant = "") {
  element.textContent = message;
  element.className = "status-banner";
  if (variant) {
    element.classList.add(variant);
  }
}

function createCell(text) {
  const td = document.createElement("td");
  td.textContent = text;
  return td;
}

function appendDefinitionRow(dl, label, value) {
  const dt = document.createElement("dt");
  dt.textContent = label;
  const dd = document.createElement("dd");
  dd.textContent = value;
  dl.append(dt, dd);
}

async function loadSpeciesOptions() {
  const select = document.querySelector("#species-filter");
  try {
    const speciesList = await apiGet("/api/pets/species-list");
    if (!Array.isArray(speciesList)) return;
    while (select.options.length > 1) {
      select.remove(1);
    }
    for (const species of speciesList) {
      const option = document.createElement("option");
      option.value = species;
      option.textContent = species;
      select.append(option);
    }
  } catch {
    // Non-fatal: the main pet table error banner surfaces connectivity issues.
  }
}

async function loadPets() {
  const statusEl = document.querySelector("#pets-status");
  const tbody = document.querySelector("#pets-table-body");
  const countPill = document.querySelector("#pets-count-pill");
  const pageInfo = document.querySelector("#page-info");
  const prevBtn = document.querySelector("#prev-page-btn");
  const nextBtn = document.querySelector("#next-page-btn");

  tbody.replaceChildren();
  setBanner(statusEl, "Loading clinic pets…");

  const params = new URLSearchParams({
    page: String(state.page),
    size: String(state.size),
    sort: state.sort
  });
  if (state.species.trim() !== "") {
    params.set("species", state.species.trim());
  }

  try {
    const pageData = await apiGet(`/api/pets?${params.toString()}`);
    const rows = pageData?.content;
    if (!Array.isArray(rows)) {
      throw new Error("Unexpected response shape: expected paged 'content' array.");
    }

    countPill.textContent = `${pageData.totalElements ?? rows.length} total`;
    const totalPages = Math.max(1, pageData.totalPages ?? 1);
    const currentPage = (pageData.number ?? 0) + 1;
    pageInfo.textContent = `Page ${currentPage} of ${totalPages}`;
    prevBtn.disabled = Boolean(pageData.first);
    nextBtn.disabled = Boolean(pageData.last);

    if (rows.length === 0) {
      setBanner(
        statusEl,
        state.species
          ? `No pets found for species "${state.species}".`
          : "No clinic pets registered yet.",
        "empty"
      );
      return;
    }

    setBanner(statusEl, "");
    for (const pet of rows) {
      const tr = document.createElement("tr");
      if (state.selectedPetId === pet.id) {
        tr.classList.add("selected-row");
      }

      tr.append(
        createCell(String(pet.id)),
        createCell(pet.microchipNumber ?? "—"),
        createCell(pet.name ?? "—"),
        createCell(pet.species ?? "—"),
        createCell(pet.breed || "—"),
        createCell(pet.age != null ? String(pet.age) : "—")
      );

      const actionTd = document.createElement("td");
      const viewBtn = document.createElement("button");
      viewBtn.type = "button";
      viewBtn.className = "btn btn-outline btn-sm";
      viewBtn.textContent = "Inspect";
      viewBtn.addEventListener("click", () => loadPetDetail(pet.id));
      actionTd.append(viewBtn);
      tr.append(actionTd);

      tbody.append(tr);
    }
  } catch (error) {
    countPill.textContent = "0 total";
    prevBtn.disabled = true;
    nextBtn.disabled = true;
    setBanner(statusEl, error.message, "error");
  }
}

async function loadPetDetail(petId) {
  const statusEl = document.querySelector("#pet-detail-status");
  const contentEl = document.querySelector("#pet-detail-content");
  const idPill = document.querySelector("#detail-id-pill");
  const fieldsEl = document.querySelector("#pet-detail-fields");
  const ownerEl = document.querySelector("#pet-owner-info");
  const vaxList = document.querySelector("#pet-vaccinations-list");
  const apptList = document.querySelector("#pet-appointments-list");

  state.selectedPetId = Number(petId);
  idPill.textContent = `#${petId}`;
  contentEl.classList.add("hidden");
  setBanner(statusEl, `Loading pet #${petId}…`);

  try {
    const pet = await apiGet(`/api/pets/${encodeURIComponent(petId)}`);
    fieldsEl.replaceChildren();
    appendDefinitionRow(fieldsEl, "Pet ID", String(pet.id));
    appendDefinitionRow(fieldsEl, "Microchip", pet.microchipNumber ?? "—");
    appendDefinitionRow(fieldsEl, "Name", pet.name ?? "—");
    appendDefinitionRow(fieldsEl, "Species", pet.species ?? "—");
    appendDefinitionRow(fieldsEl, "Breed", pet.breed || "Unspecified");
    appendDefinitionRow(fieldsEl, "Age", pet.age != null ? `${pet.age} yr(s)` : "Unspecified");

    // Load linked owner, vaccinations, and appointments in parallel
    const [ownerResult, vaxResult, apptResult] = await Promise.allSettled([
      pet.ownerId != null ? apiGet(`/api/owners/${pet.ownerId}`) : Promise.resolve(null),
      apiGet(`/api/pets/${encodeURIComponent(pet.id)}/vaccinations`),
      apiGet(`/api/appointments/pet/${encodeURIComponent(pet.id)}`)
    ]);

    ownerEl.textContent = "";
    if (pet.ownerId == null) {
      ownerEl.textContent = "No owner linked to this pet yet.";
    } else if (ownerResult.status === "fulfilled" && ownerResult.value) {
      const o = ownerResult.value;
      ownerEl.textContent = `${o.firstName} ${o.lastName} · Phone: ${o.phoneNumber} (Owner #${o.id})`;
    } else {
      ownerEl.textContent = `Owner #${pet.ownerId} could not be loaded.`;
    }

    vaxList.replaceChildren();
    if (vaxResult.status === "fulfilled" && Array.isArray(vaxResult.value) && vaxResult.value.length > 0) {
      for (const v of vaxResult.value) {
        const li = document.createElement("li");
        li.textContent = `${v.vaccineName} (${v.vaccinationDate})`;
        vaxList.append(li);
      }
    } else {
      const li = document.createElement("li");
      li.textContent = "No vaccination records found.";
      vaxList.append(li);
    }

    apptList.replaceChildren();
    if (apptResult.status === "fulfilled" && Array.isArray(apptResult.value) && apptResult.value.length > 0) {
      for (const a of apptResult.value) {
        const li = document.createElement("li");
        const formattedDate = String(a.appointmentDate).replace("T", " ").slice(0, 16);
        li.textContent = `${formattedDate} · ${a.status} · ${a.veterinarianName} — ${a.reasonForVisit} (₱${a.consultationFee})`;
        apptList.append(li);
      }
    } else {
      const li = document.createElement("li");
      li.textContent = "No appointments recorded.";
      apptList.append(li);
    }

    setBanner(statusEl, "");
    contentEl.classList.remove("hidden");
    highlightSelectedPetRow();
  } catch (error) {
    contentEl.classList.add("hidden");
    const prefix = error.status === 404 ? "Not found (404): " : "Error: ";
    setBanner(statusEl, `${prefix}${error.message}`, "error");
  }
}

function highlightSelectedPetRow() {
  const rows = document.querySelectorAll("#pets-table-body tr");
  for (const row of rows) {
    const firstCell = row.querySelector("td");
    if (firstCell && Number(firstCell.textContent) === state.selectedPetId) {
      row.classList.add("selected-row");
    } else {
      row.classList.remove("selected-row");
    }
  }
}

async function loadOwners() {
  const statusEl = document.querySelector("#owners-status");
  const tbody = document.querySelector("#owners-table-body");
  tbody.replaceChildren();
  setBanner(statusEl, "Loading owners…");

  try {
    const owners = await apiGet("/api/owners");
    if (!Array.isArray(owners) || owners.length === 0) {
      setBanner(statusEl, "No pet owners recorded yet.", "empty");
      return;
    }

    setBanner(statusEl, "");
    for (const owner of owners) {
      const tr = document.createElement("tr");
      if (state.selectedOwnerId === owner.id) {
        tr.classList.add("selected-row");
      }
      tr.append(
        createCell(String(owner.id)),
        createCell(`${owner.firstName} ${owner.lastName}`),
        createCell(owner.phoneNumber),
        createCell(String(owner.petCount))
      );

      const actionTd = document.createElement("td");
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "btn btn-outline btn-sm";
      btn.textContent = "View Pets";
      btn.addEventListener("click", () => loadOwnerDetail(owner.id));
      actionTd.append(btn);
      tr.append(actionTd);
      tbody.append(tr);
    }
  } catch (error) {
    setBanner(statusEl, error.message, "error");
  }
}

async function loadOwnerDetail(ownerId) {
  const statusEl = document.querySelector("#owner-detail-status");
  const contentEl = document.querySelector("#owner-detail-content");
  const pill = document.querySelector("#owner-detail-pill");
  const fieldsEl = document.querySelector("#owner-detail-fields");
  const petsList = document.querySelector("#owner-pets-list");

  state.selectedOwnerId = Number(ownerId);
  pill.textContent = `#${ownerId}`;
  contentEl.classList.add("hidden");
  setBanner(statusEl, `Loading owner #${ownerId}…`);

  try {
    const owner = await apiGet(`/api/owners/${encodeURIComponent(ownerId)}`);
    fieldsEl.replaceChildren();
    appendDefinitionRow(fieldsEl, "Owner ID", String(owner.id));
    appendDefinitionRow(fieldsEl, "Full Name", `${owner.firstName} ${owner.lastName}`);
    appendDefinitionRow(fieldsEl, "Phone", owner.phoneNumber);

    petsList.replaceChildren();
    if (Array.isArray(owner.pets) && owner.pets.length > 0) {
      for (const pet of owner.pets) {
        const li = document.createElement("li");
        li.textContent = `#${pet.id} ${pet.name} (${pet.species}${pet.breed ? ` · ${pet.breed}` : ""}) — Microchip ${pet.microchipNumber}`;
        petsList.append(li);
      }
    } else {
      const li = document.createElement("li");
      li.textContent = "No pets linked to this owner.";
      petsList.append(li);
    }

    setBanner(statusEl, "");
    contentEl.classList.remove("hidden");
  } catch (error) {
    contentEl.classList.add("hidden");
    setBanner(statusEl, error.message, "error");
  }
}

async function loadScheduleData() {
  const apptStatus = document.querySelector("#appointments-status");
  const apptBody = document.querySelector("#appointments-table-body");
  const vetStatus = document.querySelector("#vets-status");
  const vetBody = document.querySelector("#vets-table-body");
  const vetCount = document.querySelector("#vets-count-pill");

  apptBody.replaceChildren();
  vetBody.replaceChildren();
  setBanner(apptStatus, "Loading appointments…");
  setBanner(vetStatus, "Loading veterinarians…");

  const [apptsRes, vetsRes] = await Promise.allSettled([
    apiGet("/api/appointments"),
    apiGet("/api/veterinarians")
  ]);

  if (apptsRes.status === "fulfilled") {
    const appts = apptsRes.value;
    if (!Array.isArray(appts) || appts.length === 0) {
      setBanner(apptStatus, "No appointments scheduled yet.", "empty");
    } else {
      setBanner(apptStatus, "");
      for (const a of appts) {
        const tr = document.createElement("tr");
        const formattedDate = String(a.appointmentDate).replace("T", " ").slice(0, 16);
        const statusTd = document.createElement("td");
        const badge = document.createElement("span");
        badge.className = "badge";
        badge.textContent = a.status;
        statusTd.append(badge);

        tr.append(
          createCell(String(a.id)),
          createCell(formattedDate),
          createCell(`${a.petName} (${a.species})`),
          createCell(a.ownerName || "Unassigned"),
          createCell(a.veterinarianName),
          createCell(a.reasonForVisit),
          createCell(`₱${Number(a.consultationFee).toFixed(2)}`),
          statusTd
        );
        apptBody.append(tr);
      }
    }
  } else {
    setBanner(apptStatus, apptsRes.reason.message, "error");
  }

  if (vetsRes.status === "fulfilled") {
    const vets = vetsRes.value;
    vetCount.textContent = String(Array.isArray(vets) ? vets.length : 0);
    if (!Array.isArray(vets) || vets.length === 0) {
      setBanner(vetStatus, "No veterinarians listed.", "empty");
    } else {
      setBanner(vetStatus, "");
      for (const v of vets) {
        const tr = document.createElement("tr");
        tr.append(
          createCell(String(v.id)),
          createCell(`${v.firstName} ${v.lastName}`),
          createCell(v.specialization),
          createCell(v.licenseNumber)
        );
        vetBody.append(tr);
      }
    }
  } else {
    setBanner(vetStatus, vetsRes.reason.message, "error");
  }
}

function initTabs() {
  const buttons = document.querySelectorAll(".tab-btn");
  const sections = document.querySelectorAll(".tab-section");

  for (const btn of buttons) {
    btn.addEventListener("click", () => {
      const targetId = btn.dataset.tab;
      for (const b of buttons) {
        b.classList.toggle("active", b === btn);
      }
      for (const sec of sections) {
        sec.classList.toggle("hidden", sec.id !== targetId);
        sec.classList.toggle("active", sec.id === targetId);
      }
      if (targetId === "owners-panel") {
        loadOwners();
      } else if (targetId === "schedule-panel") {
        loadScheduleData();
      }
    });
  }
}

function initEventHandlers() {
  document.querySelector("#pet-filter-form").addEventListener("submit", (e) => {
    e.preventDefault();
    const customSpecies = document.querySelector("#custom-species-input").value.trim();
    const dropdownSpecies = document.querySelector("#species-filter").value;
    state.species = customSpecies || dropdownSpecies;
    state.sort = document.querySelector("#sort-select").value;
    state.size = Number(document.querySelector("#size-select").value) || 5;
    state.page = 0;
    loadPets();
  });

  document.querySelector("#reset-filters-btn").addEventListener("click", () => {
    document.querySelector("#species-filter").value = "";
    document.querySelector("#custom-species-input").value = "";
    document.querySelector("#sort-select").value = "id,asc";
    document.querySelector("#size-select").value = "5";
    state.species = "";
    state.sort = "id,asc";
    state.size = 5;
    state.page = 0;
    loadPets();
  });

  document.querySelector("#prev-page-btn").addEventListener("click", () => {
    if (state.page > 0) {
      state.page -= 1;
      loadPets();
    }
  });

  document.querySelector("#next-page-btn").addEventListener("click", () => {
    state.page += 1;
    loadPets();
  });

  document.querySelector("#pet-id-lookup-form").addEventListener("submit", (e) => {
    e.preventDefault();
    const rawId = document.querySelector("#pet-id-input").value.trim();
    if (rawId) {
      loadPetDetail(rawId);
    }
  });

  document.querySelector("#reload-owners-btn").addEventListener("click", loadOwners);
  document.querySelector("#reload-appointments-btn").addEventListener("click", loadScheduleData);
}

document.addEventListener("DOMContentLoaded", () => {
  const apiLabel = document.querySelector("#api-base-label");
  apiLabel.textContent = `API: ${API_BASE || window.location.origin} (${API_BASE ? "Cross-Origin" : "Same-Origin"})`;

  initTabs();
  initEventHandlers();
  loadSpeciesOptions();
  loadPets();
});
