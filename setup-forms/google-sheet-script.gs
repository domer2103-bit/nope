// NOPE. form receiver. Paste this into Extensions > Apps Script in your Google Sheet.
// It saves each sign-up and feedback answer as a new row.

var COLUMNS = {
  'Sign-ups': ['time', 'email', 'name', 'phone', 'beta', 'consent', 'ref'],
  'Feedback': ['time', 'would_use', 'daily_scroll', 'apps', 'apps_other', 'interruption', 'tone',
               'would_pay', 'age', 'comments', 'email', 'consent', 'ref']
};
var TABS = { signup: 'Sign-ups', feedback: 'Feedback' };

function doPost(e) {
  var p = (e && e.parameter) || {};
  var tab = TABS[p.form];
  if (!tab || p.website) return ContentService.createTextOutput('ignored');

  var lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    var ss = SpreadsheetApp.getActiveSpreadsheet();
    var sheet = ss.getSheetByName(tab);
    var cols = COLUMNS[tab];
    if (!sheet) {
      sheet = ss.insertSheet(tab);
      sheet.appendRow(cols);
      sheet.setFrozenRows(1);
      sheet.getRange(1, 1, 1, cols.length).setFontWeight('bold');
    }
    sheet.appendRow(cols.map(function (c) { return c === 'time' ? new Date() : clean(p[c]); }));
  } finally {
    lock.releaseLock();
  }
  return ContentService.createTextOutput('ok');
}

// Visiting the web app link in a browser shows this, so you know it's working.
function doGet() {
  return ContentService.createTextOutput('NOPE. form receiver is running.');
}

// Keeps text short and stops anyone sneaking a spreadsheet formula in.
function clean(v) {
  v = String(v == null ? '' : v).slice(0, 2000);
  return /^[=+\-@]/.test(v) ? "'" + v : v;
}
