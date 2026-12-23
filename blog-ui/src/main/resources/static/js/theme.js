// Hell/Dunkel-Umschalter. Pico richtet sich nach prefers-color-scheme, solange <html> kein
// data-theme hat; hat jemand umgeschaltet, steht die Wahl im localStorage und gilt als data-theme.
// Das Skript wird im <head> ohne defer geladen: so ist das Theme gesetzt, bevor die Seite
// gezeichnet wird, und sie blitzt nicht kurz im falschen Modus auf.
(function () {
    const storageKey = "blog-theme";
    const root = document.documentElement;
    const systemDark = window.matchMedia("(prefers-color-scheme: dark)");

    function storedTheme() {
        try {
            return localStorage.getItem(storageKey);
        } catch (error) {
            // localStorage kann gesperrt sein (z. B. private Fenster mit strengen Einstellungen)
            return null;
        }
    }

    function effectiveTheme() {
        return root.dataset.theme || (systemDark.matches ? "dark" : "light");
    }

    const initialTheme = storedTheme();
    if (initialTheme === "light" || initialTheme === "dark") {
        root.dataset.theme = initialTheme;
    }

    function updateButton(button) {
        const dark = effectiveTheme() === "dark";
        // das Symbol zeigt, wohin der Klick wechselt; SVG-Elemente kennen die Eigenschaft
        // .hidden nicht, deshalb über das Attribut
        button.querySelector(".icon-sun").toggleAttribute("hidden", !dark);
        button.querySelector(".icon-moon").toggleAttribute("hidden", dark);
        const label = dark ? "Zu hellem Design wechseln" : "Zu dunklem Design wechseln";
        button.setAttribute("aria-label", label);
        button.title = label;
    }

    document.addEventListener("DOMContentLoaded", function () {
        const button = document.getElementById("theme-toggle");
        if (!button) {
            return;
        }
        // ohne JavaScript bliebe der Knopf wirkungslos, deshalb ist er erst jetzt sichtbar
        button.hidden = false;
        updateButton(button);

        button.addEventListener("click", function () {
            const nextTheme = effectiveTheme() === "dark" ? "light" : "dark";
            root.dataset.theme = nextTheme;
            try {
                localStorage.setItem(storageKey, nextTheme);
            } catch (error) {
                // nicht speicherbar: gilt dann nur bis zum nächsten Seitenaufruf
            }
            updateButton(button);
        });

        // ohne eigene Wahl folgt die Seite einem Wechsel der Systemeinstellung
        systemDark.addEventListener("change", function () {
            updateButton(button);
        });
    });
})();
