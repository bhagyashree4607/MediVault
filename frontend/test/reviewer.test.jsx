import React from 'react';
import {render,screen,cleanup,fireEvent} from '@testing-library/react';
import '@testing-library/jest-dom/vitest';
import {MemoryRouter} from 'react-router-dom';
import {describe,afterEach,it,expect,vi} from 'vitest';
import {Workspace,Login} from '../src/App.jsx';
import {api} from '../src/api.js';
vi.mock('../src/api.js',()=>({api:vi.fn()}));
const reviewer={id:1,name:'QA Reviewer',role:'REVIEWER'};
const medicine={id:1,name:'<img src=x onerror=alert(1)>',sku:'QA-1',manufacturer:'Demo',category:'Demo',available_stock:1,minimum_stock:2,unit:'unit',tax_rate:0};
const dashboard={todaySales:0,monthlyRevenue:0,medicineCount:1,availableStock:1,lowStockCount:1,nearExpiryCount:0,expiredBatchCount:0,inventoryValue:1,salesTrend:[],recentInvoices:[]};
function mount(path,user=reviewer){return render(<MemoryRouter initialEntries={[path]}><Workspace user={user} onLogout={()=>{}}/></MemoryRouter>);}
afterEach(()=>{cleanup();vi.resetAllMocks();});
describe('Read-only presentation',()=>{
 it('hides write navigation and redirects direct billing route',async()=>{
  api.mockImplementation(path=>Promise.resolve(path==='/dashboard'?dashboard:[]));mount('/billing');
  expect(await screen.findByRole('heading',{name:'Dashboard'})).toBeInTheDocument();
  expect(screen.queryByRole('link',{name:'New billing'})).not.toBeInTheDocument();
  expect(screen.queryByRole('link',{name:'New bill'})).not.toBeInTheDocument();
  expect(screen.queryByRole('link',{name:'Team accounts'})).not.toBeInTheDocument();
 });
 it('shows inventory, hides mutations and renders hostile HTML as text',async()=>{
  api.mockResolvedValue([medicine]);mount('/inventory');
  expect(await screen.findByText(medicine.name)).toBeInTheDocument();
  expect(document.querySelector('img')).toBeNull();
  expect(screen.queryByRole('button',{name:'Add medicine'})).not.toBeInTheDocument();
  expect(screen.queryByRole('link',{name:'Receive stock'})).not.toBeInTheDocument();
  expect(screen.queryByRole('button',{name:/Edit/})).not.toBeInTheDocument();
  expect(screen.queryByRole('button',{name:/Archive/})).not.toBeInTheDocument();
 });
 it('shows supplier and purchase views without write controls',async()=>{
  api.mockResolvedValue([]);mount('/suppliers');
  expect(await screen.findByRole('heading',{name:'Suppliers'})).toBeInTheDocument();
  expect(screen.queryByRole('button',{name:'Add supplier'})).not.toBeInTheDocument();
  fireEvent.click(screen.getByRole('link',{name:'Purchases'}));
  expect(await screen.findByText('Purchase history')).toBeInTheDocument();
  expect(screen.queryByRole('button',{name:'Confirm receipt'})).not.toBeInTheDocument();
 });
 it('operators retain inventory controls',async()=>{
  api.mockResolvedValue([medicine]);mount('/inventory',{...reviewer,role:'PHARMACIST'});
  expect(await screen.findByText(medicine.name)).toBeInTheDocument();
  expect(screen.getByRole('button',{name:'Add medicine'})).toBeInTheDocument();
  expect(screen.getByRole('button',{name:/Edit/})).toBeInTheDocument();
 });
 it('login surfaces server failure',async()=>{
  api.mockRejectedValue(new Error('Invalid email or password'));
  render(<Login onLogin={vi.fn()}/>);
  fireEvent.change(screen.getByLabelText('Email address'),{target:{value:'qa@example.invalid'}});
  fireEvent.change(screen.getByLabelText('Password'),{target:{value:'wrong-password'}});
  fireEvent.click(screen.getByRole('button',{name:'Sign in'}));
  expect(await screen.findByText('Invalid email or password')).toBeInTheDocument();
 });
});
