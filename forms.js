// Shared sending code for join.html and feedback.html.
(function () {
  var endpoint = (window.NOPE_FORM_ENDPOINT || "").trim();
  var contact = (window.NOPE_CONTACT_EMAIL || "").trim();

  document.querySelectorAll('[data-contact]').forEach(function (el) {
    if (contact) { el.innerHTML = '<a href="mailto:' + contact + '">' + contact + '</a>'; }
  });
  if (!endpoint) {
    document.querySelectorAll('[data-testmode]').forEach(function (el) { el.classList.remove('hide'); });
  }

  // Read a form into plain fields. Checkbox groups become "A, B, C".
  function collect(form) {
    var out = {};
    Array.prototype.forEach.call(form.elements, function (el) {
      if (!el.name || el.disabled) return;
      if ((el.type === 'checkbox' || el.type === 'radio') && !el.checked) return;
      var v = el.type === 'checkbox' && el.value === 'on' ? 'yes' : el.value.trim();
      if (!v) return;
      out[el.name] = out[el.name] ? out[el.name] + ', ' + v : v;
    });
    return out;
  }

  function send(data) {
    if (!endpoint) {
      console.log('[NOPE] TEST MODE, not saved:', data);
      return new Promise(function (r) { setTimeout(r, 500); });
    }
    var body = new URLSearchParams(data);
    // Google Apps Script does not send CORS headers, so the reply cannot be read.
    // no-cors still delivers the data reliably.
    return fetch(endpoint, { method: 'POST', mode: 'no-cors', body: body });
  }

  window.NopeForm = function (formId, opts) {
    var form = document.getElementById(formId);
    var err = form.querySelector('.err');
    var btn = form.querySelector('button[type=submit]');
    var btnText = btn.textContent;

    form.addEventListener('change', function (e) {
      var q = e.target.closest('.q'); if (q) q.classList.remove('bad');
    });

    form.addEventListener('submit', function (e) {
      e.preventDefault();
      err.textContent = '';
      form.querySelectorAll('.q.bad').forEach(function (q) { q.classList.remove('bad'); });

      var problem = opts.validate ? opts.validate(form) : null;
      if (problem) {
        err.textContent = problem.msg;
        if (problem.q) { problem.q.classList.add('bad'); problem.q.scrollIntoView({ behavior: 'smooth', block: 'center' }); }
        return;
      }

      var data = collect(form);
      if (data.website) { opts.done(); return; } // bot filled the hidden field
      delete data.website;
      data.form = opts.name;
      data.page = location.pathname.split('/').pop() || 'index';
      var p = new URLSearchParams(location.search);
      if (p.get('ref')) data.ref = p.get('ref').slice(0, 40);

      btn.disabled = true; btn.textContent = 'Sending…';
      send(data).then(function () {
        opts.done(data);
      }).catch(function () {
        btn.disabled = false; btn.textContent = btnText;
        err.textContent = 'That didn’t send. Check your signal and try again.';
      });
    });
  };
})();
