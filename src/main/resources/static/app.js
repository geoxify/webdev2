const API_BASE = window.APP_CONFIG?.API_BASE ?? "http://localhost:8080";
const FETCH_CREDENTIALS = API_BASE ? "include" : "same-origin";

const state = {
  page: 0,
  size: 5,
  sort: "id,asc",
  species: "",
  selectedPetId: null,
  selectedOwnerId: null,
  editingPetId: null,
  editingOwnerId: null,
  currentUser: null,
  csrf: null,
  inFlight: {
    login: false,
    petSubmit: false,
    ownerSubmit: false,
    bookAppt: false,
    completeVisit: false,
    patchAge: false
  }
};

function isManager() {
  return state.currentUser?.role === "ROLE_MANAGER";
}

function isReader() {
  return state.currentUser?.role === "ROLE_READER";
}

function isOwnerRole() {
  return state.currentUser?.role === "ROLE_OWNER";
}

async function fetchCsrfToken() {
  const response = await fetch(`${API_BASE}/api/auth/csrf`, {
    method: "GET",
    credentials: FETCH_CREDENTIALS,
    headers: { Accept: "application/json" }
  });
  if (!response.ok) {
    throw new Error(`Unable to fetch CSRF token (${response.status})`);
  }
  const csrf = await response.json();
  state.csrf = csrf;
  return csrf;
}

/**
 * Unified HTTP helper handling session credentials, CSRF tokens on mutations,
 * JSON responses, 204 No Content, ErrorResponse field errors, 401 session recovery,
 * non-JSON server error bodies, and network failures safely.
 */
async function request(path, options = {}) {
  const method = (options.method || "GET").toUpperCase();
  const isMutation = ["POST", "PUT", "PATCH", "DELETE"].includes(method);

  if (isMutation && !state.csrf?.token) {
    await fetchCsrfToken();
  }

  const headers = {
    Accept: "application/json",
    ...(options.headers || {})
  };
  if (isMutation && state.csrf?.headerName && state.csrf?.token && !options.skipCsrf) {
    headers[state.csrf.headerName] = state.csrf.token;
  }

  let response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      ...options,
      method,
      credentials: FETCH_CREDENTIALS,
      headers
    });
  } catch {
    throw new Error(
      `Unable to reach API at ${API_BASE || window.location.origin}. Check that the Spring Boot server is running and retry.`
    );
  }

  const contentType = response.headers.get("content-type") || "";
  const body = response.status === 204
    ? null
    : contentType.includes("application/json")
      ? await response.json()
      : await response.text();

  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    let fieldErrors = [];
    if (typeof body === "object" && body !== null) {
      if (body.message) {
        message = body.message;
      }
      if (Array.isArray(body.errors)) {
        fieldErrors = body.errors;
      }
    } else if (typeof body === "string" && body.trim() !== "" && !body.trim().startsWith("<")) {
      message = body.trim();
    }

    if (response.status === 401 && !options.skipAuthRecovery) {
      showSignedOutShell("Session expired or authentication required (401). Please sign in again.", "error");
    }

    const err = new Error(message);
    err.status = response.status;
    err.details = body;
    err.fieldErrors = fieldErrors;
    throw err;
  }

  return body;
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

function createActionButton(label, className, onClick) {
  const btn = document.createElement("button");
  btn.type = "button";
  btn.className = className;
  btn.textContent = label;
  btn.addEventListener("click", onClick);
  return btn;
}

function appendDefinitionRow(dl, label, value) {
  const dt = document.createElement("dt");
  dt.textContent = label;
  const dd = document.createElement("dd");
  dd.textContent = value;
  dl.append(dt, dd);
}

function clearFieldErrors(formEl, attrName) {
  for (const span of formEl.querySelectorAll(`[${attrName}]`)) {
    span.textContent = "";
  }
  for (const input of formEl.querySelectorAll("input, select")) {
    input.classList.remove("input-invalid");
  }
}

function applyFieldErrors(formEl, attrName, fieldErrors, fieldInputMap) {
  if (!Array.isArray(fieldErrors)) return;
  for (const fe of fieldErrors) {
    const span = formEl.querySelector(`[${attrName}="${fe.field}"]`);
    if (span) {
      span.textContent = fe.message;
    }
    const inputEl = fieldInputMap[fe.field];
    if (inputEl) {
      inputEl.classList.add("input-invalid");
    }
  }
}

function showConfirmDialog({ title, message, confirmLabel = "Confirm" }) {
  const dialog = document.querySelector("#confirm-dialog");
  const titleEl = document.querySelector("#confirm-dialog-title");
  const msgEl = document.querySelector("#confirm-dialog-message");
  const proceedBtn = document.querySelector("#confirm-proceed-btn");
  const cancelBtn = document.querySelector("#confirm-cancel-btn");

  titleEl.textContent = title;
  msgEl.textContent = message;
  proceedBtn.textContent = confirmLabel;

  return new Promise((resolve) => {
    const cleanup = (result) => {
      proceedBtn.removeEventListener("click", onProceed);
      cancelBtn.removeEventListener("click", onCancel);
      dialog.removeEventListener("cancel", onDialogCancel);
      if (dialog.open) {
        dialog.close();
      }
      resolve(result);
    };
    const onProceed = () => cleanup(true);
    const onCancel = () => cleanup(false);
    const onDialogCancel = (e) => {
      e.preventDefault();
      cleanup(false);
    };

    proceedBtn.addEventListener("click", onProceed);
    cancelBtn.addEventListener("click", onCancel);
    dialog.addEventListener("cancel", onDialogCancel);
    dialog.showModal();
  });
}

/* ============================================================================
 * Dropdown / Relationship Selectors (Always Populated from Backend API)
 * ========================================================================== */

async function loadSpeciesOptions() {
  const select = document.querySelector("#species-filter");
  const current = select.value;
  try {
    const speciesList = await request("/api/pets/species-list");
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
    if (speciesList.includes(current)) {
      select.value = current;
    }
  } catch {
    // Main table banner reports connectivity issues.
  }
}

async function loadOwnerSelectorOptions() {
  const select = document.querySelector("#pet-owner-input");
  const previous = select.value;
  try {
    const owners = await request("/api/owners");
    while (select.options.length > 1) {
      select.remove(1);
    }
    if (Array.isArray(owners)) {
      for (const owner of owners) {
        const option = document.createElement("option");
        option.value = String(owner.id);
        option.textContent = `#${owner.id} · ${owner.firstName} ${owner.lastName} (${owner.phoneNumber})`;
        select.append(option);
      }
    }
    if (previous && Array.from(select.options).some((opt) => opt.value === previous)) {
      select.value = previous;
    }
  } catch {
    // Non-fatal here; Owner tab or form error surfaces connectivity failures.
  }
}

async function loadPetSelectorForBooking() {
  const select = document.querySelector("#appt-pet-input");
  const previous = select.value;
  try {
    const pageData = await request("/api/pets?page=0&size=100&sort=name,asc");
    const pets = pageData?.content || [];
    while (select.options.length > 1) {
      select.remove(1);
    }
    for (const pet of pets) {
      const option = document.createElement("option");
      option.value = String(pet.id);
      option.textContent = `#${pet.id} · ${pet.name} (${pet.species} · ${pet.microchipNumber})`;
      select.append(option);
    }
    if (previous && Array.from(select.options).some((opt) => opt.value === previous)) {
      select.value = previous;
    }
  } catch {
    // Appointment panel banner reports errors.
  }
}

/* ============================================================================
 * TAB 1: Pets CRUD & Detail
 * ========================================================================== */

function resetPetFormToCreateMode(clearStatus = true) {
  const form = document.querySelector("#pet-crud-form");
  form.reset();
  clearFieldErrors(form, "data-pet-error");
  state.editingPetId = null;
  document.querySelector("#pet-form-title").textContent = "Register New Pet";
  document.querySelector("#pet-form-mode").textContent = "Create Mode (POST)";
  document.querySelector("#pet-submit-btn").textContent = "Register Pet";
  document.querySelector("#pet-cancel-edit-btn").classList.add("hidden");
  if (clearStatus) {
    setBanner(document.querySelector("#pet-form-status"), "");
  }
}

async function startEditPet(petId) {
  const statusEl = document.querySelector("#pet-form-status");
  const form = document.querySelector("#pet-crud-form");
  clearFieldErrors(form, "data-pet-error");
  setBanner(statusEl, `Loading Pet #${petId} for editing…`);

  try {
    await loadOwnerSelectorOptions();
    const pet = await request(`/api/pets/${encodeURIComponent(petId)}`);
    state.editingPetId = pet.id;

    document.querySelector("#pet-microchip-input").value = pet.microchipNumber ?? "";
    document.querySelector("#pet-name-input").value = pet.name ?? "";
    document.querySelector("#pet-species-input").value = pet.species ?? "";
    document.querySelector("#pet-breed-input").value = pet.breed ?? "";
    document.querySelector("#pet-age-input").value = pet.age != null ? String(pet.age) : "";
    document.querySelector("#pet-owner-input").value = pet.ownerId != null ? String(pet.ownerId) : "";

    document.querySelector("#pet-form-title").textContent = `Edit Pet #${pet.id}`;
    document.querySelector("#pet-form-mode").textContent = `Edit Mode (PUT /api/pets/${pet.id})`;
    document.querySelector("#pet-submit-btn").textContent = "Save Changes (PUT)";
    document.querySelector("#pet-cancel-edit-btn").classList.remove("hidden");
    setBanner(statusEl, `Loaded Pet #${pet.id} (${pet.name}). Update fields and save, or Cancel Edit.`, "");
    form.scrollIntoView({ behavior: "smooth", block: "nearest" });
  } catch (error) {
    setBanner(statusEl, error.message, "error");
  }
}

async function handlePetFormSubmit(e) {
  e.preventDefault();
  if (state.inFlight.petSubmit) return;

  const form = e.currentTarget;
  const statusEl = document.querySelector("#pet-form-status");
  const submitBtn = document.querySelector("#pet-submit-btn");
  const fieldInputMap = {
    microchipNumber: document.querySelector("#pet-microchip-input"),
    name: document.querySelector("#pet-name-input"),
    species: document.querySelector("#pet-species-input"),
    breed: document.querySelector("#pet-breed-input"),
    age: document.querySelector("#pet-age-input"),
    ownerId: document.querySelector("#pet-owner-input")
  };

  clearFieldErrors(form, "data-pet-error");

  const microchipNumber = fieldInputMap.microchipNumber.value.trim();
  const name = fieldInputMap.name.value.trim();
  const species = fieldInputMap.species.value.trim();
  const breedRaw = fieldInputMap.breed.value.trim();
  const ageRaw = fieldInputMap.age.value.trim();
  const ownerRaw = fieldInputMap.ownerId.value;

  const clientErrors = [];
  if (microchipNumber.length < 3 || microchipNumber.length > 50) {
    clientErrors.push({ field: "microchipNumber", message: "microchipNumber must be between 3 and 50 characters" });
  }
  if (!name) {
    clientErrors.push({ field: "name", message: "name is required" });
  }
  if (!species) {
    clientErrors.push({ field: "species", message: "species is required" });
  }
  let age = null;
  if (ageRaw !== "") {
    const parsedAge = Number(ageRaw);
    if (!Number.isInteger(parsedAge) || parsedAge < 0) {
      clientErrors.push({ field: "age", message: "age must be a non-negative whole number" });
    } else {
      age = parsedAge;
    }
  }

  if (clientErrors.length > 0) {
    applyFieldErrors(form, "data-pet-error", clientErrors, fieldInputMap);
    setBanner(statusEl, "Please fix the highlighted fields before submitting.", "error");
    return;
  }

  const payload = {
    microchipNumber,
    name,
    species,
    breed: breedRaw === "" ? null : breedRaw,
    age,
    ownerId: ownerRaw === "" ? null : Number(ownerRaw)
  };

  const isEdit = state.editingPetId != null;
  const endpoint = isEdit ? `/api/pets/${encodeURIComponent(state.editingPetId)}` : "/api/pets";
  const method = isEdit ? "PUT" : "POST";

  state.inFlight.petSubmit = true;
  submitBtn.disabled = true;
  submitBtn.textContent = isEdit ? "Saving…" : "Registering…";
  setBanner(statusEl, isEdit ? `Updating Pet #${state.editingPetId}…` : "Registering new pet…");

  try {
    const saved = await request(endpoint, {
      method,
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload)
    });

    resetPetFormToCreateMode(false);
    setBanner(
      statusEl,
      isEdit
        ? `Updated Pet #${saved.id} (${saved.name}) successfully.`
        : `Registered Pet #${saved.id} (${saved.name}) successfully.`,
      "success"
    );

    await Promise.all([loadSpeciesOptions(), loadPets()]);
    await loadPetDetail(saved.id);
    if (state.selectedOwnerId != null) {
      loadOwners();
    }
  } catch (error) {
    applyFieldErrors(form, "data-pet-error", error.fieldErrors, fieldInputMap);
    const prefix = error.status ? `Error (${error.status}): ` : "";
    setBanner(statusEl, `${prefix}${error.message}`, "error");
  } finally {
    state.inFlight.petSubmit = false;
    submitBtn.disabled = false;
    submitBtn.textContent = state.editingPetId != null ? "Save Changes (PUT)" : "Register Pet";
  }
}

async function handleDeletePet(pet) {
  const confirmed = await showConfirmDialog({
    title: `Delete Pet #${pet.id}?`,
    message: `Are you sure you want to delete "${pet.name}" (${pet.species}, Microchip ${pet.microchipNumber})? Pets with existing clinic appointment history are protected and will return a 409 conflict.`,
    confirmLabel: "Delete Pet"
  });
  if (!confirmed) return;

  const statusEl = document.querySelector("#pets-status");
  setBanner(statusEl, `Deleting Pet #${pet.id}…`);

  try {
    await request(`/api/pets/${encodeURIComponent(pet.id)}`, { method: "DELETE" });
    if (state.editingPetId === pet.id) {
      resetPetFormToCreateMode(true);
    }
    if (state.selectedPetId === pet.id) {
      state.selectedPetId = null;
      document.querySelector("#detail-id-pill").textContent = "None selected";
      document.querySelector("#pet-detail-content").classList.add("hidden");
      setBanner(
        document.querySelector("#pet-detail-status"),
        "Selected pet was deleted. Select another pet to inspect details."
      );
    }
    await Promise.all([loadSpeciesOptions(), loadPets()]);
    setBanner(statusEl, `Deleted Pet #${pet.id} (${pet.name}).`, "success");
  } catch (error) {
    const prefix = error.status ? `Error (${error.status}): ` : "";
    setBanner(statusEl, `${prefix}${error.message}`, "error");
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
    const pageData = await request(`/api/pets?${params.toString()}`);
    const rows = pageData?.content;
    if (!Array.isArray(rows)) {
      throw new Error("Unexpected response shape: expected paged 'content' array.");
    }

    // Handle deleting the last item on a non-first page by moving back to a valid page.
    if (rows.length === 0 && state.page > 0 && (pageData.totalElements ?? 0) > 0) {
      state.page = Math.max(0, (pageData.totalPages ?? 1) - 1);
      return loadPets();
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
      const actionGroup = document.createElement("div");
      actionGroup.className = "row-actions";
      actionGroup.append(
        createActionButton("Inspect", "btn btn-outline btn-sm", () => loadPetDetail(pet.id))
      );
      if (isManager()) {
        actionGroup.append(
          createActionButton("Edit", "btn btn-secondary btn-sm", () => startEditPet(pet.id)),
          createActionButton("Delete", "btn btn-danger-outline btn-sm", () => handleDeletePet(pet))
        );
      }
      actionTd.append(actionGroup);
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
  const patchAgeInput = document.querySelector("#pet-patch-age-input");
  const patchStatus = document.querySelector("#pet-patch-status");

  state.selectedPetId = Number(petId);
  idPill.textContent = `#${petId}`;
  contentEl.classList.add("hidden");
  setBanner(patchStatus, "");
  setBanner(statusEl, `Loading pet #${petId}…`);

  try {
    const pet = await request(`/api/pets/${encodeURIComponent(petId)}`);
    fieldsEl.replaceChildren();
    appendDefinitionRow(fieldsEl, "Pet ID", String(pet.id));
    appendDefinitionRow(fieldsEl, "Microchip", pet.microchipNumber ?? "—");
    appendDefinitionRow(fieldsEl, "Name", pet.name ?? "—");
    appendDefinitionRow(fieldsEl, "Species", pet.species ?? "—");
    appendDefinitionRow(fieldsEl, "Breed", pet.breed || "Unspecified");
    appendDefinitionRow(fieldsEl, "Age", pet.age != null ? `${pet.age} yr(s)` : "Unspecified");
    patchAgeInput.value = pet.age != null ? String(pet.age) : "";

    const [ownerResult, vaxResult, apptResult] = await Promise.allSettled([
      pet.ownerId != null ? request(`/api/owners/${pet.ownerId}`) : Promise.resolve(null),
      request(`/api/pets/${encodeURIComponent(pet.id)}/vaccinations`),
      request(`/api/appointments/pet/${encodeURIComponent(pet.id)}`)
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
        li.textContent = `${formattedDate} · ${a.status} · ${a.veterinarianName} — ${a.reasonForVisit} (₱${Number(a.consultationFee).toFixed(2)})`;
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

async function handlePatchPetAge(e) {
  e.preventDefault();
  if (state.selectedPetId == null || state.inFlight.patchAge) return;

  const statusEl = document.querySelector("#pet-patch-status");
  const ageInput = document.querySelector("#pet-patch-age-input");
  const submitBtn = document.querySelector("#pet-patch-age-btn");
  const parsedAge = Number(ageInput.value.trim());

  if (ageInput.value.trim() === "" || !Number.isInteger(parsedAge) || parsedAge < 0) {
    setBanner(statusEl, "Enter a valid non-negative age to patch.", "error");
    return;
  }

  state.inFlight.patchAge = true;
  submitBtn.disabled = true;
  setBanner(statusEl, `Patching age for Pet #${state.selectedPetId}…`);

  try {
    const updated = await request(`/api/pets/${encodeURIComponent(state.selectedPetId)}`, {
      method: "PATCH",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ age: parsedAge })
    });
    await loadPets();
    await loadPetDetail(updated.id);
    setBanner(document.querySelector("#pet-patch-status"), `Patched Pet #${updated.id} age to ${updated.age}.`, "success");
  } catch (error) {
    setBanner(statusEl, error.message, "error");
  } finally {
    state.inFlight.patchAge = false;
    submitBtn.disabled = false;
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

/* ============================================================================
 * TAB 2: Owners CRUD & Detail
 * ========================================================================== */

function resetOwnerFormToCreateMode(clearStatus = true) {
  const form = document.querySelector("#owner-crud-form");
  form.reset();
  clearFieldErrors(form, "data-owner-error");
  state.editingOwnerId = null;
  document.querySelector("#owner-form-title").textContent = "Register New Owner";
  document.querySelector("#owner-form-mode").textContent = "Create Mode (POST)";
  document.querySelector("#owner-submit-btn").textContent = "Register Owner";
  document.querySelector("#owner-cancel-edit-btn").classList.add("hidden");
  if (clearStatus) {
    setBanner(document.querySelector("#owner-form-status"), "");
  }
}

async function startEditOwner(ownerId) {
  const statusEl = document.querySelector("#owner-form-status");
  const form = document.querySelector("#owner-crud-form");
  clearFieldErrors(form, "data-owner-error");
  setBanner(statusEl, `Loading Owner #${ownerId} for editing…`);

  try {
    const owner = await request(`/api/owners/${encodeURIComponent(ownerId)}`);
    state.editingOwnerId = owner.id;
    document.querySelector("#owner-first-name-input").value = owner.firstName ?? "";
    document.querySelector("#owner-last-name-input").value = owner.lastName ?? "";
    document.querySelector("#owner-phone-input").value = owner.phoneNumber ?? "";

    document.querySelector("#owner-form-title").textContent = `Edit Owner #${owner.id}`;
    document.querySelector("#owner-form-mode").textContent = `Edit Mode (PUT /api/owners/${owner.id})`;
    document.querySelector("#owner-submit-btn").textContent = "Save Changes (PUT)";
    document.querySelector("#owner-cancel-edit-btn").classList.remove("hidden");
    setBanner(statusEl, `Loaded Owner #${owner.id} (${owner.firstName} ${owner.lastName}).`);
    form.scrollIntoView({ behavior: "smooth", block: "nearest" });
  } catch (error) {
    setBanner(statusEl, error.message, "error");
  }
}

async function handleOwnerFormSubmit(e) {
  e.preventDefault();
  if (state.inFlight.ownerSubmit) return;

  const form = e.currentTarget;
  const statusEl = document.querySelector("#owner-form-status");
  const submitBtn = document.querySelector("#owner-submit-btn");
  const fieldInputMap = {
    firstName: document.querySelector("#owner-first-name-input"),
    lastName: document.querySelector("#owner-last-name-input"),
    phoneNumber: document.querySelector("#owner-phone-input")
  };

  clearFieldErrors(form, "data-owner-error");

  const firstName = fieldInputMap.firstName.value.trim();
  const lastName = fieldInputMap.lastName.value.trim();
  const phoneNumber = fieldInputMap.phoneNumber.value.trim();

  const clientErrors = [];
  if (!firstName) {
    clientErrors.push({ field: "firstName", message: "firstName is required" });
  }
  if (!lastName) {
    clientErrors.push({ field: "lastName", message: "lastName is required" });
  }
  if (phoneNumber.length < 7 || phoneNumber.length > 20) {
    clientErrors.push({ field: "phoneNumber", message: "phoneNumber must be between 7 and 20 characters" });
  }

  if (clientErrors.length > 0) {
    applyFieldErrors(form, "data-owner-error", clientErrors, fieldInputMap);
    setBanner(statusEl, "Please correct the highlighted owner fields.", "error");
    return;
  }

  const isEdit = state.editingOwnerId != null;
  const endpoint = isEdit ? `/api/owners/${encodeURIComponent(state.editingOwnerId)}` : "/api/owners";
  const method = isEdit ? "PUT" : "POST";

  state.inFlight.ownerSubmit = true;
  submitBtn.disabled = true;
  submitBtn.textContent = isEdit ? "Saving…" : "Registering…";
  setBanner(statusEl, isEdit ? `Updating Owner #${state.editingOwnerId}…` : "Registering new owner…");

  try {
    const saved = await request(endpoint, {
      method,
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ firstName, lastName, phoneNumber })
    });

    resetOwnerFormToCreateMode(false);
    setBanner(
      statusEl,
      isEdit
        ? `Updated Owner #${saved.id} (${saved.firstName} ${saved.lastName}) successfully.`
        : `Registered Owner #${saved.id} (${saved.firstName} ${saved.lastName}) successfully.`,
      "success"
    );

    await Promise.all([loadOwners(), loadOwnerSelectorOptions()]);
    await loadOwnerDetail(saved.id);
  } catch (error) {
    applyFieldErrors(form, "data-owner-error", error.fieldErrors, fieldInputMap);
    const prefix = error.status ? `Error (${error.status}): ` : "";
    setBanner(statusEl, `${prefix}${error.message}`, "error");
  } finally {
    state.inFlight.ownerSubmit = false;
    submitBtn.disabled = false;
    submitBtn.textContent = state.editingOwnerId != null ? "Save Changes (PUT)" : "Register Owner";
  }
}

async function handleDeleteOwner(owner) {
  const confirmed = await showConfirmDialog({
    title: `Delete Owner #${owner.id}?`,
    message: `Are you sure you want to delete "${owner.firstName} ${owner.lastName}" (${owner.phoneNumber})? Owners who still have registered pets cannot be deleted (409 Conflict).`,
    confirmLabel: "Delete Owner"
  });
  if (!confirmed) return;

  const statusEl = document.querySelector("#owners-status");
  setBanner(statusEl, `Deleting Owner #${owner.id}…`);

  try {
    await request(`/api/owners/${encodeURIComponent(owner.id)}`, { method: "DELETE" });
    if (state.editingOwnerId === owner.id) {
      resetOwnerFormToCreateMode(true);
    }
    if (state.selectedOwnerId === owner.id) {
      state.selectedOwnerId = null;
      document.querySelector("#owner-detail-pill").textContent = "None selected";
      document.querySelector("#owner-detail-content").classList.add("hidden");
      setBanner(
        document.querySelector("#owner-detail-status"),
        "Selected owner was deleted. Select another owner to inspect details."
      );
    }
    await Promise.all([loadOwners(), loadOwnerSelectorOptions()]);
    setBanner(statusEl, `Deleted Owner #${owner.id} (${owner.firstName} ${owner.lastName}).`, "success");
  } catch (error) {
    const prefix = error.status ? `Error (${error.status}): ` : "";
    setBanner(statusEl, `${prefix}${error.message}`, "error");
  }
}

async function loadOwners() {
  const statusEl = document.querySelector("#owners-status");
  const tbody = document.querySelector("#owners-table-body");
  tbody.replaceChildren();
  setBanner(statusEl, "Loading owners…");

  try {
    const owners = await request("/api/owners");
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
      const actionGroup = document.createElement("div");
      actionGroup.className = "row-actions";
      actionGroup.append(
        createActionButton("View Pets", "btn btn-outline btn-sm", () => loadOwnerDetail(owner.id))
      );
      if (isManager()) {
        actionGroup.append(
          createActionButton("Edit", "btn btn-secondary btn-sm", () => startEditOwner(owner.id)),
          createActionButton("Delete", "btn btn-danger-outline btn-sm", () => handleDeleteOwner(owner))
        );
      }
      actionTd.append(actionGroup);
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
    const owner = await request(`/api/owners/${encodeURIComponent(ownerId)}`);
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

/* ============================================================================
 * TAB 3: Appointments, Veterinarians & Atomic Business Workflows
 * ========================================================================== */

function populateScheduledAppointmentSelect(appointments) {
  const select = document.querySelector("#visit-appt-input");
  const previous = select.value;
  while (select.options.length > 1) {
    select.remove(1);
  }
  const scheduled = (appointments || []).filter((a) => a.status === "SCHEDULED");
  for (const a of scheduled) {
    const option = document.createElement("option");
    option.value = String(a.id);
    const formattedDate = String(a.appointmentDate).replace("T", " ").slice(0, 16);
    option.textContent = `#${a.id} · ${a.petName} (${a.species}) with ${a.veterinarianName} on ${formattedDate} (₱${Number(a.consultationFee).toFixed(2)})`;
    select.append(option);
  }
  if (previous && Array.from(select.options).some((opt) => opt.value === previous)) {
    select.value = previous;
  }
}

function populateVetSelector(vets) {
  const select = document.querySelector("#appt-vet-input");
  const previous = select.value;
  while (select.options.length > 1) {
    select.remove(1);
  }
  for (const v of vets || []) {
    const option = document.createElement("option");
    option.value = String(v.id);
    option.textContent = `#${v.id} · ${v.firstName} ${v.lastName} (${v.specialization})`;
    select.append(option);
  }
  if (previous && Array.from(select.options).some((opt) => opt.value === previous)) {
    select.value = previous;
  }
}

async function handleBookAppointmentSubmit(e) {
  e.preventDefault();
  if (state.inFlight.bookAppt) return;

  const form = e.currentTarget;
  const statusEl = document.querySelector("#book-appt-status");
  const submitBtn = document.querySelector("#book-appt-submit-btn");
  const fieldInputMap = {
    petId: document.querySelector("#appt-pet-input"),
    veterinarianId: document.querySelector("#appt-vet-input"),
    appointmentDate: document.querySelector("#appt-date-input"),
    reasonForVisit: document.querySelector("#appt-reason-input")
  };

  clearFieldErrors(form, "data-book-error");

  const petId = fieldInputMap.petId.value;
  const veterinarianId = fieldInputMap.veterinarianId.value;
  const rawDate = fieldInputMap.appointmentDate.value;
  const reasonForVisit = fieldInputMap.reasonForVisit.value.trim();
  const urgent = document.querySelector("#appt-urgent-input").checked;

  const clientErrors = [];
  if (!petId) clientErrors.push({ field: "petId", message: "Please select a pet" });
  if (!veterinarianId) clientErrors.push({ field: "veterinarianId", message: "Please select a veterinarian" });
  if (!rawDate) clientErrors.push({ field: "appointmentDate", message: "Date & time is required" });
  if (reasonForVisit.length < 3) {
    clientErrors.push({ field: "reasonForVisit", message: "Reason must be at least 3 characters" });
  }

  if (clientErrors.length > 0) {
    applyFieldErrors(form, "data-book-error", clientErrors, fieldInputMap);
    setBanner(statusEl, "Please complete all required appointment fields.", "error");
    return;
  }

  const normalizedDate = rawDate.length === 16 ? `${rawDate}:00` : rawDate;

  state.inFlight.bookAppt = true;
  submitBtn.disabled = true;
  submitBtn.textContent = "Booking…";
  setBanner(statusEl, "Booking appointment with server-calculated fee…");

  try {
    const created = await request("/api/appointments/book", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        petId: Number(petId),
        veterinarianId: Number(veterinarianId),
        appointmentDate: normalizedDate,
        reasonForVisit,
        urgent
      })
    });

    form.reset();
    await loadScheduleData();
    setBanner(
      statusEl,
      `Booked Appointment #${created.id} for ${created.petName} with ${created.veterinarianName} (Fee: ₱${Number(created.consultationFee).toFixed(2)}).`,
      "success"
    );
  } catch (error) {
    applyFieldErrors(form, "data-book-error", error.fieldErrors, fieldInputMap);
    const prefix = error.status ? `Error (${error.status}): ` : "";
    setBanner(statusEl, `${prefix}${error.message}`, "error");
  } finally {
    state.inFlight.bookAppt = false;
    submitBtn.disabled = false;
    submitBtn.textContent = "Book Appointment";
  }
}

async function handleCompleteVisitSubmit(e) {
  e.preventDefault();
  if (state.inFlight.completeVisit) return;

  const form = e.currentTarget;
  const statusEl = document.querySelector("#complete-visit-status");
  const submitBtn = document.querySelector("#complete-visit-submit-btn");
  const fieldInputMap = {
    appointmentId: document.querySelector("#visit-appt-input"),
    vaccineName: document.querySelector("#visit-vaccine-input"),
    vaccinationDate: document.querySelector("#visit-date-input")
  };

  clearFieldErrors(form, "data-visit-error");

  const appointmentId = fieldInputMap.appointmentId.value;
  const vaccineName = fieldInputMap.vaccineName.value.trim();
  const vaccinationDate = fieldInputMap.vaccinationDate.value;

  const clientErrors = [];
  if (!appointmentId) {
    clientErrors.push({ field: "appointmentId", message: "Please select a SCHEDULED appointment" });
  }
  if (!vaccineName) {
    clientErrors.push({ field: "vaccineName", message: "vaccineName is required" });
  }
  if (!vaccinationDate) {
    clientErrors.push({ field: "vaccinationDate", message: "vaccinationDate is required" });
  }

  if (clientErrors.length > 0) {
    applyFieldErrors(form, "data-visit-error", clientErrors, fieldInputMap);
    setBanner(statusEl, "Please complete all fields for the atomic visit workflow.", "error");
    return;
  }

  state.inFlight.completeVisit = true;
  submitBtn.disabled = true;
  submitBtn.textContent = "Committing…";
  setBanner(statusEl, `Completing Appointment #${appointmentId} and recording ${vaccineName}…`);

  try {
    const updated = await request(`/api/appointments/${encodeURIComponent(appointmentId)}/complete-visit`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ vaccineName, vaccinationDate })
    });

    form.reset();
    await loadScheduleData();
    if (state.selectedPetId === updated.petId) {
      await loadPetDetail(updated.petId);
    }
    setBanner(
      statusEl,
      `Atomic transaction committed: Appointment #${updated.id} is now COMPLETED (₱${Number(updated.consultationFee).toFixed(2)}) and "${vaccineName}" was recorded for ${updated.petName}.`,
      "success"
    );
  } catch (error) {
    applyFieldErrors(form, "data-visit-error", error.fieldErrors, fieldInputMap);
    const prefix = error.status ? `Error (${error.status}): ` : "";
    setBanner(statusEl, `${prefix}${error.message}`, "error");
  } finally {
    state.inFlight.completeVisit = false;
    submitBtn.disabled = false;
    submitBtn.textContent = "Complete Visit & Save Vaccine";
  }
}

async function handleCancelAppointment(appt) {
  const confirmed = await showConfirmDialog({
    title: `Cancel Appointment #${appt.id}?`,
    message: `Cancel scheduled appointment #${appt.id} for ${appt.petName} with ${appt.veterinarianName} on ${String(appt.appointmentDate).replace("T", " ").slice(0, 16)}?`,
    confirmLabel: "Cancel Appointment"
  });
  if (!confirmed) return;

  const statusEl = document.querySelector("#appointments-status");
  setBanner(statusEl, `Cancelling Appointment #${appt.id}…`);

  try {
    const updated = await request(`/api/appointments/${encodeURIComponent(appt.id)}/cancel`, {
      method: "PATCH"
    });
    await loadScheduleData();
    if (state.selectedPetId === updated.petId) {
      await loadPetDetail(updated.petId);
    }
    setBanner(statusEl, `Appointment #${updated.id} marked CANCELLED.`, "success");
  } catch (error) {
    const prefix = error.status ? `Error (${error.status}): ` : "";
    setBanner(statusEl, `${prefix}${error.message}`, "error");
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
    request("/api/appointments"),
    request("/api/veterinarians"),
    loadPetSelectorForBooking()
  ]);

  if (apptsRes.status === "fulfilled") {
    const appts = apptsRes.value;
    populateScheduledAppointmentSelect(Array.isArray(appts) ? appts : []);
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
        if (a.status === "COMPLETED") badge.classList.add("badge-completed");
        if (a.status === "CANCELLED") badge.classList.add("badge-cancelled");
        badge.textContent = a.status;
        statusTd.append(badge);

        const actionTd = document.createElement("td");
        if (a.status === "SCHEDULED" && isManager()) {
          const actionGroup = document.createElement("div");
          actionGroup.className = "row-actions";
          actionGroup.append(
            createActionButton("Complete Visit", "btn btn-outline btn-sm", () => {
              document.querySelector("#visit-appt-input").value = String(a.id);
              document.querySelector("#visit-vaccine-input").focus();
              document.querySelector("#complete-visit-form").scrollIntoView({ behavior: "smooth", block: "nearest" });
            }),
            createActionButton("Cancel", "btn btn-danger-outline btn-sm", () => handleCancelAppointment(a))
          );
          actionTd.append(actionGroup);
        } else {
          actionTd.textContent = "—";
        }

        tr.append(
          createCell(String(a.id)),
          createCell(formattedDate),
          createCell(`${a.petName} (${a.species})`),
          createCell(a.ownerName || "Unassigned"),
          createCell(a.veterinarianName),
          createCell(a.reasonForVisit),
          createCell(`₱${Number(a.consultationFee).toFixed(2)}`),
          statusTd,
          actionTd
        );
        apptBody.append(tr);
      }
    }
  } else {
    setBanner(apptStatus, apptsRes.reason.message, "error");
  }

  if (vetsRes.status === "fulfilled") {
    const vets = vetsRes.value;
    populateVetSelector(Array.isArray(vets) ? vets : []);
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

function showSignedOutShell(message = "Sign in to access the veterinary clinic portal.", variant = "") {
  state.currentUser = null;
  state.selectedPetId = null;
  state.selectedOwnerId = null;
  state.species = "";
  state.sort = "id,asc";
  state.size = 5;
  state.page = 0;
  document.querySelector("#species-filter").value = "";
  document.querySelector("#custom-species-input").value = "";
  document.querySelector("#sort-select").value = "id,asc";
  document.querySelector("#size-select").value = "5";
  resetPetFormToCreateMode(true);
  resetOwnerFormToCreateMode(true);

  document.querySelector("#auth-header-controls").classList.add("hidden");
  document.querySelector("#current-user-label").textContent = "Signed out";
  document.querySelector("#current-role-pill").textContent = "—";
  document.querySelector("#app-workspace").classList.add("hidden");
  document.querySelector("#auth-panel").classList.remove("hidden");
  document.querySelector("#pets-table-body").replaceChildren();
  document.querySelector("#owners-table-body").replaceChildren();
  document.querySelector("#appointments-table-body").replaceChildren();
  document.querySelector("#reports-table-body").replaceChildren();
  document.querySelector("#pet-detail-content").classList.add("hidden");
  document.querySelector("#owner-detail-content").classList.add("hidden");
  setBanner(document.querySelector("#auth-status"), message, variant);
}

function applyRoleVisibility() {
  const manager = isManager();
  const reader = isReader();
  const ownerRole = isOwnerRole();

  document.querySelector("#pet-form-card").classList.toggle("hidden", !manager);
  document.querySelector("#owner-form-card").classList.toggle("hidden", !manager);
  document.querySelector("#book-appt-card").classList.toggle("hidden", !manager);
  document.querySelector("#complete-visit-card").classList.toggle("hidden", !manager);
  document.querySelector("#pet-patch-age-form").classList.toggle("hidden", reader);
  document.querySelector("#tab-reports").classList.toggle("hidden", ownerRole);

  const roleBanner = document.querySelector("#role-banner");
  if (manager) {
    roleBanner.textContent = "Role: ROLE_MANAGER — Full clinic CRUD, appointment booking, and atomic visit workflows enabled.";
  } else if (reader) {
    roleBanner.textContent = "Role: ROLE_READER — Read-only clinic & reports access. Write actions are hidden in UI and rejected (403) by the backend.";
  } else if (ownerRole) {
    roleBanner.textContent = `Role: ROLE_OWNER (Owner #${state.currentUser?.ownerId ?? "N/A"}) — Scoped to your own profile & pets. Cross-owner access and clinic-wide edits are rejected (403) by the backend.`;
  } else {
    roleBanner.textContent = "";
  }
}

async function enterAuthenticatedApp(user) {
  state.currentUser = user;
  document.querySelector("#auth-panel").classList.add("hidden");
  document.querySelector("#app-workspace").classList.remove("hidden");
  document.querySelector("#auth-header-controls").classList.remove("hidden");
  document.querySelector("#current-user-label").textContent = `${user.displayName} (@${user.username})`;
  document.querySelector("#current-role-pill").textContent = user.role;

  applyRoleVisibility();

  // Reset active tab to Patients without triggering duplicate network fetches
  activateTab("pets-panel", false);

  const initialLoads = [loadSpeciesOptions(), loadPets()];
  if (isManager()) {
    initialLoads.push(loadOwnerSelectorOptions());
  }
  await Promise.allSettled(initialLoads);
}

async function loadWorkloadReport() {
  const statusEl = document.querySelector("#reports-status");
  const tbody = document.querySelector("#reports-table-body");
  tbody.replaceChildren();
  setBanner(statusEl, "Loading veterinarian workload report…");

  try {
    const rows = await request("/api/reports/workload");
    if (!Array.isArray(rows) || rows.length === 0) {
      setBanner(statusEl, "No workload metrics available.", "empty");
      return;
    }
    setBanner(statusEl, "");
    for (const r of rows) {
      const tr = document.createElement("tr");
      tr.append(
        createCell(String(r.veterinarianId)),
        createCell(r.veterinarianName),
        createCell(r.specialization),
        createCell(r.licenseNumber),
        createCell(String(r.totalAppointments)),
        createCell(String(r.scheduledCount)),
        createCell(`₱${Number(r.totalFeeBilled).toFixed(2)}`)
      );
      tbody.append(tr);
    }
  } catch (error) {
    setBanner(statusEl, `Error (${error.status || "?"}): ${error.message}`, "error");
  }
}

async function handleLoginSubmit(e) {
  e.preventDefault();
  if (state.inFlight.login) return;

  const statusEl = document.querySelector("#auth-status");
  const submitBtn = document.querySelector("#login-submit-btn");
  const usernameInput = document.querySelector("#login-username-input");
  const passwordInput = document.querySelector("#login-password-input");

  const username = usernameInput.value.trim();
  const password = passwordInput.value;

  if (!username || !password) {
    setBanner(statusEl, "Both username and password are required.", "error");
    return;
  }

  state.inFlight.login = true;
  submitBtn.disabled = true;
  submitBtn.textContent = "Signing in…";
  setBanner(statusEl, "Verifying credentials…");

  try {
    await fetchCsrfToken();
    const user = await request("/api/auth/login", {
      method: "POST",
      skipAuthRecovery: true,
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ username, password })
    });
    passwordInput.value = "";
    // Fetch rotated post-authentication CSRF token
    await fetchCsrfToken();
    await enterAuthenticatedApp(user);
  } catch (error) {
    setBanner(statusEl, error.message || "Sign in failed.", "error");
  } finally {
    state.inFlight.login = false;
    submitBtn.disabled = false;
    submitBtn.textContent = "Sign In";
  }
}

async function handleLogout() {
  try {
    await request("/api/auth/logout", {
      method: "POST",
      skipAuthRecovery: true
    });
  } catch {
    // Clear UI state regardless
  }
  state.csrf = null;
  await fetchCsrfToken().catch(() => {});
  showSignedOutShell("Signed out successfully.", "success");
}

/* ============================================================================
 * Tabs & Event Wiring
 * ========================================================================== */

function activateTab(targetId, triggerLoad = true) {
  const buttons = document.querySelectorAll(".tab-btn");
  const sections = document.querySelectorAll(".tab-section");

  for (const b of buttons) {
    const isTarget = b.dataset.tab === targetId;
    b.classList.toggle("active", isTarget);
    b.setAttribute("aria-selected", isTarget ? "true" : "false");
  }
  for (const sec of sections) {
    sec.classList.toggle("hidden", sec.id !== targetId);
    sec.classList.toggle("active", sec.id === targetId);
  }
  if (!triggerLoad || !state.currentUser) return;
  if (targetId === "pets-panel") {
    if (isManager()) {
      loadOwnerSelectorOptions();
    }
  } else if (targetId === "owners-panel") {
    loadOwners();
  } else if (targetId === "schedule-panel") {
    loadScheduleData();
  } else if (targetId === "reports-panel") {
    loadWorkloadReport();
  }
}

function initTabs() {
  const buttons = Array.from(document.querySelectorAll(".tab-btn"));

  for (const btn of buttons) {
    btn.addEventListener("click", () => {
      activateTab(btn.dataset.tab, true);
    });
    btn.addEventListener("keydown", (e) => {
      if (!["ArrowRight", "ArrowLeft", "Home", "End"].includes(e.key)) return;
      const visibleButtons = buttons.filter((b) => !b.classList.contains("hidden"));
      const idx = visibleButtons.indexOf(btn);
      if (idx === -1 || visibleButtons.length === 0) return;
      let nextIdx = idx;
      if (e.key === "ArrowRight") {
        nextIdx = (idx + 1) % visibleButtons.length;
      } else if (e.key === "ArrowLeft") {
        nextIdx = (idx - 1 + visibleButtons.length) % visibleButtons.length;
      } else if (e.key === "Home") {
        nextIdx = 0;
      } else if (e.key === "End") {
        nextIdx = visibleButtons.length - 1;
      }
      const nextBtn = visibleButtons[nextIdx];
      e.preventDefault();
      nextBtn.focus();
      activateTab(nextBtn.dataset.tab, true);
    });
  }
}

function initEventHandlers() {
  document.querySelector("#login-form").addEventListener("submit", handleLoginSubmit);
  document.querySelector("#logout-btn").addEventListener("click", handleLogout);
  document.querySelector("#reload-reports-btn").addEventListener("click", loadWorkloadReport);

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

  document.querySelector("#reload-pets-btn").addEventListener("click", loadPets);
  document.querySelector("#pet-crud-form").addEventListener("submit", handlePetFormSubmit);
  document.querySelector("#pet-cancel-edit-btn").addEventListener("click", () => resetPetFormToCreateMode(true));
  document.querySelector("#pet-clear-btn").addEventListener("click", () => resetPetFormToCreateMode(true));
  document.querySelector("#pet-patch-age-form").addEventListener("submit", handlePatchPetAge);

  document.querySelector("#reload-owners-btn").addEventListener("click", loadOwners);
  document.querySelector("#owner-crud-form").addEventListener("submit", handleOwnerFormSubmit);
  document.querySelector("#owner-cancel-edit-btn").addEventListener("click", () => resetOwnerFormToCreateMode(true));
  document.querySelector("#owner-clear-btn").addEventListener("click", () => resetOwnerFormToCreateMode(true));

  document.querySelector("#reload-appointments-btn").addEventListener("click", loadScheduleData);
  document.querySelector("#book-appt-form").addEventListener("submit", handleBookAppointmentSubmit);
  document.querySelector("#complete-visit-form").addEventListener("submit", handleCompleteVisitSubmit);
}

document.addEventListener("DOMContentLoaded", async () => {
  const apiLabel = document.querySelector("#api-base-label");
  apiLabel.textContent = `API: ${API_BASE || window.location.origin} (${API_BASE ? "Cross-Origin" : "Same-Origin"})`;

  initTabs();
  initEventHandlers();

  try {
    await fetchCsrfToken();
    const user = await request("/api/auth/me", { skipAuthRecovery: true });
    await enterAuthenticatedApp(user);
  } catch (error) {
    if (error.status === 401) {
      showSignedOutShell("Sign in with your clinic account to access patient records.");
    } else {
      showSignedOutShell(error.message || "Unable to connect to clinic API.", "error");
    }
  }
});
