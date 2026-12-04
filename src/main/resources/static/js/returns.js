const returnModal = document.getElementById("returnModal");

function openReturnModal() {
    returnModal.classList.add("show");
    document.body.style.overflow = "hidden";
}

function closeReturnModal() {
    returnModal.classList.remove("show");
    document.body.style.overflow = "";
}


returnModal.addEventListener("click", function (event) {
    if (event.target === returnModal) {
        closeReturnModal();
    }
});

document.addEventListener("keydown", function (event) {
    if (event.key === "Escape" && returnModal.classList.contains("show")) {
        closeReturnModal();
    }
});