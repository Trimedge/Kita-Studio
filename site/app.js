// Small interactions only: the menu, the header edge, the reveals and the download label.
(() => {
  // ?static shows everything at once, for screenshots and printing.
  if (new URLSearchParams(location.search).has("static")) {
    document.documentElement.classList.remove("js");
  }
  const header = document.getElementById("header");
  const nav = document.getElementById("nav");
  const navToggle = document.getElementById("navToggle");

  // The header gains a hairline once the page moves.
  const onScroll = () => {
    header.classList.toggle("is-scrolled", window.scrollY > 8);
  };
  onScroll();
  window.addEventListener("scroll", onScroll, { passive: true });

  // Menu on small screens.
  if (navToggle && nav) {
    const close = () => {
      nav.classList.remove("is-open");
      navToggle.setAttribute("aria-expanded", "false");
    };
    navToggle.addEventListener("click", () => {
      const open = nav.classList.toggle("is-open");
      navToggle.setAttribute("aria-expanded", String(open));
    });
    nav.addEventListener("click", (event) => {
      if (event.target.closest("a")) close();
    });
    document.addEventListener("keydown", (event) => {
      if (event.key === "Escape") close();
    });
  }

  // Name the download after the visitor's system. The link itself goes to the release page,
  // where every installer is listed.
  const agent = navigator.userAgent.toLowerCase();
  let system = "";
  if (agent.includes("windows")) system = "Windows";
  else if (agent.includes("mac")) system = "macOS";
  else if (agent.includes("linux") && !agent.includes("android")) system = "Linux";
  if (system) {
    document.querySelectorAll("[data-os-label]").forEach((label) => {
      label.textContent = label.dataset.osShort
        ? label.dataset.osShort.replace("{os}", system)
        : "Download for " + system;
    });
  }

  // Reveal sections as they come in, but never hide anything if the observer is missing.
  const reveals = document.querySelectorAll(".reveal");
  if ("IntersectionObserver" in window) {
    const observer = new IntersectionObserver((entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        }
      });
    }, { threshold: 0.12, rootMargin: "0px 0px -6% 0px" });
    reveals.forEach((element) => observer.observe(element));
  } else {
    reveals.forEach((element) => element.classList.add("is-visible"));
  }
  window.kitaRevealReady = true;

  const year = document.getElementById("year");
  if (year) year.textContent = String(new Date().getFullYear());
})();
