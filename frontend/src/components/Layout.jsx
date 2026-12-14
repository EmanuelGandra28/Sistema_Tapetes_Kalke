import {NavLink, useNavigate} from 'react-router-dom';
import {
    BarChart3,
    Box,
    ClipboardList,
    Factory,
    HandCoins,
    LayoutDashboard,
    LogOut,
    MessageCircle,
    PackageSearch,
    Receipt,
    Settings,
    ShoppingBag,
    Truck,
    Users,
    WalletCards
} from 'lucide-react';
import {useAuth} from '../contexts/AuthContext';
import Logo from './Logo';
import Ajuda from './Ajuda';
import Novidades from './Novidades';
import {SinoSeguranca} from './AvisosSeguranca';
import {CARGO_ROTULO} from '../services/permissoes';

const links = [['dashboard', '/dashboard', 'Dashboard', LayoutDashboard], ['clientes', '/clientes', 'Clientes', Users], ['funcionarios', '/funcionarios', 'Funcionários', Users], ['produtos', '/produtos', 'Estoque', Box], ['vendas', '/vendas', 'Vendas', ShoppingBag], ['compras', '/compras', 'Compras', WalletCards], ['fornecedores', '/fornecedores', 'Fornecedores', Users], ['producao', '/ordens-producao', 'Produção', Factory], ['entregas', '/entregas', 'Entregas', Truck], ['envios', '/envios', 'Envios', PackageSearch], ['contas_receber', '/contas-receber', 'Contas a receber', HandCoins], ['despesas', '/despesas', 'Despesas', Receipt],['reativacao', '/reativacao', 'Reativação', MessageCircle], ['relatorios', '/relatorios', 'Relatórios', BarChart3], ['configuracoes', '/configuracoes', 'Configurações', Settings]];
export default function Layout({children}) {
    const {user, canPage, logout, servidorFora} = useAuth();
    const navigate = useNavigate();
    const leave = async () => {
        await logout();
        navigate('/login');
    };
    return <div className="app-shell">
        <aside>
            <Logo variante="menu" />
            <nav>{links.filter(([key]) => canPage(key)).map(([key, to, label, Icon]) => <NavLink key={key} to={to} title={label} aria-label={label}><Icon
                size={18}/><span>{label}</span></NavLink>)}</nav>
            <div className="account"><span>{user?.nome}</span><small>{CARGO_ROTULO[user?.cargo] ?? user?.cargo}</small>
                <button onClick={leave} title="Sair" aria-label="Sair"><LogOut size={16}/><span>Sair</span></button>
            </div>
        </aside>
        <div className="content">
            <header className="topbar"><span><ClipboardList size={18}/> Gestão operacional</span><span className="topbar-acoes"><SinoSeguranca/><Novidades/></span></header>
            {servidorFora && <p className="aviso-servidor" role="status">Sem resposta do servidor. Se o sistema ficou um tempo sem uso, ele leva até 1 minuto para acordar. Tentando de novo a cada 10 segundos: quando ele voltar, a tela se atualiza sozinha (ou vai para o login, se a sessão tiver vencido).</p>}
            <main>{children}</main>
            <Ajuda/>
        </div>
    </div>;
}