/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0.
 *
 * onde.io marketing site — minimal JS. The site is intentionally
 * static; this script only does two things:
 *   1) Lazy-set the verify.aryamind.ma iframe `src` after the rest of
 *      the page paints, so the WASM verifier load doesn't block the
 *      first paint of the home page hero.
 *   2) Light client-side validation on the pilot inquiry form so the
 *      form is usable before the operator wires a real backend.
 *
 * No tracking, no analytics, no third-party scripts. The CSP on the
 * deployed site (configured by the static host) should reflect that.
 */

(function () {
  'use strict';

  // ---------------------------------------------------------------
  // (1) Lazy iframe activation for the demo embed on /index.html.
  //     The iframe ships with src="https://verify.aryamind.ma/" so
  //     it works without JS; if JS is enabled we replace the src
  //     after window load to avoid contending for first paint.
  // ---------------------------------------------------------------
  function lazyDemoEmbed() {
    var iframe = document.querySelector('.demo-embed iframe');
    if (!iframe) { return; }
    // If the iframe already has a src and the browser supports
    // loading="lazy", there is nothing more to do — let the browser
    // handle deferral. This branch is for older browsers.
    if (!('loading' in HTMLIFrameElement.prototype)) {
      var originalSrc = iframe.getAttribute('src');
      iframe.removeAttribute('src');
      window.addEventListener('load', function () {
        // Defer to next tick so the rest of the page renders first.
        setTimeout(function () { iframe.setAttribute('src', originalSrc); }, 100);
      });
    }
  }

  // ---------------------------------------------------------------
  // (2) Pilot inquiry form — lightweight client-side validation.
  //     The form `action` is a mailto: fallback so it works
  //     end-to-end during local testing; the operator wires a real
  //     backend per EXECUTION_NOTES.md before going live.
  //
  //     We do NOT preventDefault on submit unless validation fails;
  //     we let the browser handle the actual submission.
  // ---------------------------------------------------------------
  function wirePilotForm() {
    var form = document.getElementById('pilot-inquiry-form');
    if (!form) { return; }

    form.addEventListener('submit', function (e) {
      // Browser-native validation handles required fields; this
      // hook is the place to add a "honeypot" or rate-limit check
      // when the real backend is wired. Today it is a pass-through.
      var pitch = form.querySelector('input[name="pitch"]:checked');
      if (!pitch) {
        e.preventDefault();
        alert('Please choose which pitch fits you (Witness, Store, or "let\'s discuss").');
        return;
      }
      // Allow the form to submit normally.
    });
  }

  // ---------------------------------------------------------------
  // Bootstrap on DOMContentLoaded.
  // ---------------------------------------------------------------
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', function () {
      lazyDemoEmbed();
      wirePilotForm();
    });
  } else {
    lazyDemoEmbed();
    wirePilotForm();
  }
})();
