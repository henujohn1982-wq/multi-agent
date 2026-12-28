const forms = document.querySelectorAll('form');
async function setup() {
  const response = await fetch('/api/modes');
  if (!response.ok) throw new Error();
  const modes = await response.json();
  for (const form of forms) {
    const route = form.dataset.route;
    const button = form.querySelector('button');
    const output = form.querySelector('output');
    const nodes = form.querySelectorAll('[data-agent]');
    form.querySelector('.mode').textContent = modes[route] ? '在线调用' : '离线演示';
    button.disabled = false;
    form.onsubmit = async event => {
      event.preventDefault();
      button.disabled = true;
      nodes.forEach(node => node.classList.remove('active'));
      output.textContent = '正在运行…';
      try {
        const message = form.querySelector('textarea').value;
        const response = await fetch('/api/' + route, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ message })
        });
        const data = await response.json();
        if (!response.ok) throw new Error(data.error || '运行失败');
        nodes.forEach(node => node.classList.toggle('active', data.agents.includes(node.dataset.agent)));
        output.textContent = data.answer;
      } catch (e) {
        output.textContent = e.message;
      } finally {
        button.disabled = false;
      }
    };
  }
}
setup().catch(() => {
  forms.forEach(form => form.querySelector('.mode').textContent = '配置读取失败');
});
