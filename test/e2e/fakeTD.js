// A small stateful stand-in for the Todoist API v1, for browser tests. Not the real thing.
module.exports = function fake(init) {
  const st = { user: init.user || { email: 'x@example.com' }, projects: init.projects || [], sections: init.sections || [],
    items: (init.items || []).map(i => Object.assign({ labels: [], description: '', checked: false, is_deleted: false, child_order: 0 }, i)) };
  const sent = [];
  let n = 0;
  const handler = async (route) => {
    const req = route.request(), U = new URL(req.url());
    if (U.pathname.endsWith('/tasks/completed/by_due_date') || U.pathname.endsWith('/tasks/completed/by_completion_date')) {
      return route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ items: st.items.filter(i => i.checked), next_cursor: null }) });
    }
    if (U.pathname.endsWith('/tasks/quick')) {   // a rough stand-in for Todoist's quick add parser
      let text = JSON.parse(req.postData() || '{}').text || '', pr = 1, due = null;
      text = text.replace(/(^|\s)p([1-4])(?=\s|$)/i, (m, a, d) => { pr = 5 - Number(d); return a; });
      const d = new Date(); d.setDate(d.getDate() + 1); const tom = d.toISOString().slice(0, 10);
      text = text.replace(/\s*ma(ñ|n)ana a las (\d+)/i, (m, x, h) => { due = { date: tom + 'T' + String(h).padStart(2, '0') + ':00:00' }; return ''; });
      const id = 'Q' + (++n); st.items.push({ id: id, content: text.trim(), project_id: st.projects[0].id, section_id: null, priority: pr, labels: [], description: '', checked: false, due: due });
      return route.fulfill({ status: 200, contentType: 'application/json', body: '{}' });
    }
    if (!U.pathname.endsWith('/sync')) return route.fulfill({ status: 404, body: '{}' });
    const body = new URLSearchParams(req.postData() || '');
    const status = {}, map = {};
    let cmds = [];
    try { cmds = JSON.parse(body.get('commands') || '[]'); } catch (e) {}
    const rid = id => map[id] || id;
    for (const x of cmds) {
      sent.push(x);
      const a = Object.assign({}, x.args || {});
      ['id', 'project_id', 'section_id', 'parent_id'].forEach(k => { if (a[k]) a[k] = rid(a[k]); });
      if ((x.type === 'item_add' || x.type === 'section_add') && !x.temp_id) { status[x.uuid] = { error: 'Invalid argument value (temp_id)' }; continue; }
      if (x.type === 'item_add') {
        const id = 'N' + (++n); map[x.temp_id] = id;
        st.items.push(Object.assign({ id: id, labels: [], description: '', checked: false, priority: 1, child_order: 99 }, a, { id: id }));
      } else if (x.type === 'item_update') {
        const t = st.items.find(i => i.id === a.id);
        if (t) { Object.keys(a).forEach(k => { if (k !== 'id') t[k] = a[k]; }); if (a.due === null) { t.due = null; t.duration = null; } }
      } else if (x.type === 'item_move') {
        const t = st.items.find(i => i.id === a.id);
        if (t) { if (a.section_id) { t.section_id = a.section_id; const s = st.sections.find(z => z.id === a.section_id); if (s) t.project_id = s.project_id; }
          if (a.project_id) { t.project_id = a.project_id; t.section_id = null; } if (a.parent_id) t.parent_id = a.parent_id; }
      } else if (x.type === 'item_reorder') { (a.items || []).forEach(o => { const t = st.items.find(i => i.id === rid(o.id)); if (t) t.child_order = o.child_order; });
      } else if (x.type === 'item_close') { const t = st.items.find(i => i.id === a.id); if (t) t.checked = true; }
      else if (x.type === 'item_uncomplete') { const t = st.items.find(i => i.id === a.id); if (t) t.checked = false; }
      else if (x.type === 'item_delete') { st.items = st.items.filter(i => i.id !== a.id); }
      else if (x.type === 'section_add') { const id = 'SN' + (++n); map[x.temp_id] = id; st.sections.push(Object.assign({ section_order: 99 }, a, { id: id })); }
      else if (x.type === 'section_update') { const s = st.sections.find(z => z.id === a.id); if (s) Object.assign(s, a); }
      else if (x.type === 'section_delete') { st.sections = st.sections.filter(z => z.id !== a.id); }
      status[x.uuid] = 'ok';
    }
    return route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({
      full_sync: true, sync_token: 't' + (++n), sync_status: status, temp_id_mapping: map,
      user: st.user, projects: st.projects, sections: st.sections, items: st.items.filter(i => !i.checked) }) });
  };
  return { st, sent, handler };
};
