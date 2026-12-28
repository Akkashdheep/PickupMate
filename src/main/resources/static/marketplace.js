'use strict';
const form = document.getElementById('match');
const resultBox = document.getElementById('result');
const button = form.querySelector('button');
const money = paise => new Intl.NumberFormat('en-IN', { style:'currency', currency:'INR' }).format(paise / 100);
const labels = {widthMm:'tile width (mm)',heightMm:'tile height (mm)',material:'material',shade:'shade',locality:'locality',quantity:'quantity',budgetPaise:'budget'};

function add(parent, tag, content, className) {
    const element = document.createElement(tag);
    if (className) element.className = className;
    element.textContent = content;
    parent.append(element);
    return element;
}
function numberOrNull(data, key) {
    const value = data.get(key);
    return value === '' || value == null ? null : Number(value);
}
function draw(response) {
    resultBox.replaceChildren();
    if(response.status === 'NEEDS_DETAILS') {
        add(resultBox,'div','Details needed','result-status');
        add(resultBox,'p','Please confirm ' + response.missingFields.map(key => labels[key] || key).join(' and ') + '. No dimensions are guessed.');
        return;
    }
    const result = response.result;
    if(response.status === 'MATCHED') {
        add(resultBox,'div','Match within budget','result-status');
        add(resultBox,'div',money(result.totalPaise),'total');
        add(resultBox,'p',money(result.remainingBudgetPaise) + ' left in your budget');
        for(const item of result.allocations) {
            const row = document.createElement('div'); row.className = 'allocation'; resultBox.append(row);
            const left = document.createElement('div'); row.append(left);
            add(left,'strong',item.sellerName + ' · ' + item.quantity + ' tiles');
            add(left,'small',money(item.unitPricePaise) + ' each + ' + money(item.deliveryPaise) + ' delivery');
            add(row,'strong',money(item.subtotalPaise));
        }
        add(resultBox,'p',result.explanation);
    } else if(response.status === 'OVER_BUDGET') {
        add(resultBox,'div','Over budget','result-status');
        add(resultBox,'div',money(result.totalPaise),'total');
        add(resultBox,'p',result.explanation);
    } else {
        add(resultBox,'div','No match','result-status');
        add(resultBox,'p',result.explanation);
    }
}
form.elements.scenario.addEventListener('change', () => {
    document.getElementById('b-stock').textContent = form.elements.scenario.value === 'NORMAL' ? '3' : '0';
    resultBox.replaceChildren();
    add(resultBox,'p','Inventory changed. Submit again to calculate your match.');
});
form.addEventListener('submit', async event => {
    event.preventDefault();
    const data = new FormData(form);
    const budget = numberOrNull(data, 'budget');
    const payload = {
        material:data.get('material'),shade:data.get('shade'),widthMm:numberOrNull(data,'widthMm'),heightMm:numberOrNull(data,'heightMm'),
        locality:data.get('locality'),quantity:numberOrNull(data,'quantity'),budgetPaise:budget === null ? null : Math.round(budget * 100),
        maxSellers:numberOrNull(data,'maxSellers'),scenario:data.get('scenario')
    };
    button.disabled = true;
    form.elements.scenario.disabled = true;
    resultBox.replaceChildren();
    add(resultBox,'p','Finding the cheapest compatible combination…');
    try {
        const res = await fetch('/api/marketplace/match', {method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(payload)});
        if(!res.ok) throw new Error('Please check the request (HTTP ' + res.status + ').');
        draw(await res.json());
    } catch(error) {
        resultBox.replaceChildren();
        add(resultBox,'p',error.message || 'Unable to calculate the match.','error');
    } finally {
        button.disabled = false;
        form.elements.scenario.disabled = false;
    }
});
