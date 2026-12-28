const byId = id => document.getElementById(id);
const base = '/api/pickups';
let version = 0;

async function assign(row, button) {
  button.disabled = true;
  byId('notice').textContent = '';
  try {
    const response = await fetch(base + '/' + row.id + '/assign', {method: 'POST'});
    if (response.status === 409) {
      byId('notice').textContent = 'No available driver within 5 km of #' + row.id + '. It is still pending.';
    } else {
      if (!response.ok) throw Error();
      const result = await response.json();
      byId('notice').textContent = result.driver + ' assigned to #' + row.id + '.';
    }
    await refresh();
  } catch {
    byId('notice').textContent = 'Could not confirm assignment. Refresh to check the latest status.';
  } finally {
    button.disabled = false;
  }
}

function render(row) {
  const el = byId('row').content.firstElementChild.cloneNode(true);
  const assigned = row.status === 'ASSIGNED';
  el.querySelector('.ref').textContent = '#' + row.id;
  el.querySelector('.material').textContent = row.material;
  el.querySelector('.area').textContent = row.zone + ' zone';
  el.querySelector('.badge').textContent = assigned ? 'Assigned' : 'Pending';
  el.querySelector('.driver').textContent = assigned ? row.driver + ' · ' + row.distanceKm + ' km' : 'Unassigned';
  const button = el.querySelector('button');
  button.setAttribute('aria-label', 'Assign driver to ' + row.id);
  button.addEventListener('click', () => assign(row, button));
  if (assigned) {
    el.classList.add('done');
    button.hidden = true;
  }
  return el;
}

async function refresh() {
  const request = ++version;
  const params = new URLSearchParams();
  for (const key of ['zone', 'status']) {
    if (byId(key).value) params.set(key, byId(key).value);
  }
  try {
    const response = await fetch(base + '?' + params);
    if (!response.ok) throw Error();
    const rows = await response.json();
    if (request !== version) return;
    byId('count').textContent = rows.length + (rows.length === 1 ? ' request' : ' requests');
    byId('list').replaceChildren(...rows.map(render));
    if (!rows.length) byId('list').textContent = 'No pickups match these filters.';
  } catch {
    if (request !== version) return;
    byId('count').textContent = '';
    byId('list').textContent = 'Could not load requests. Refresh to try again.';
  }
}

for (const id of ['zone', 'status']) {
  byId(id).addEventListener('change', () => {
    byId('notice').textContent = '';
    refresh();
  });
}
const events = new EventSource(base + '/events');
events.addEventListener('ready', () => {
  byId('network').textContent = '● Live updates';
  refresh();
});
events.addEventListener('assigned', refresh);
events.onerror = () => { byId('network').textContent = 'Reconnecting…'; };
refresh();
