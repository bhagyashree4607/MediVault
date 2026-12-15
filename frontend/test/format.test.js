import test from 'node:test';
import assert from 'node:assert/strict';
import {filterRows,money,date,businessDate} from '../src/format.js';
test('search is case-insensitive and searches all nominated fields',()=>{
 const rows=[{name:'Example A',sku:'A1'},{name:'Example B',sku:'B2'}];
 assert.deepEqual(filterRows(rows,' b2 ',['name','sku']),[rows[1]]);
 assert.equal(filterRows(rows,'',['name']).length,2);
});
test('formats INR and dates',()=>{
 assert.match(money(1234.5),/1,234\.50/);
 assert.equal(date('2027-02-04T00:00:00'),'2027-02-04');
 assert.match(businessDate(),/^\d{4}-\d{2}-\d{2}$/);
});
import {csvCell} from '../src/format.js';
test('CSV prevents formula interpretation and escapes quotes',()=>{
 for(const input of ['=1+2',' +1','\t=1','\r@x','\uFEFF-123'])assert.equal(csvCell(input),'"\''+input+'"');
 assert.equal(csvCell('A"B'),'"A""B"');
});
