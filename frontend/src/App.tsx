import { useEffect, useMemo, useState } from "react";
import type { FormEvent } from "react";
import {
  Boxes,
  ArrowDownToLine,
  ArrowUpFromLine,
  History,
  PackagePlus,
  RefreshCw,
  Search,
  PackageX,
  Warehouse,
  AlertCircle,
  CheckCircle2,
} from "lucide-react";
type Product = {
  id: number;
  sku: string;
  name: string;
  quantity: number;
};
type Movement = {
  id: number;
  productId: number;
  lotId: number | null;
  lotCode: string | null;
  type: "IN" | "OUT";
  quantity: number;
  reason: string;
  occurredAt: string;
};
type Notice = { kind: "ok" | "error"; text: string };
const fmt = (d: string) =>
  new Intl.DateTimeFormat("pt-BR", {
    dateStyle: "short",
    timeStyle: "short",
  }).format(new Date(d));
async function api<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch("/api" + path, {
    ...init,
    headers: { "Content-Type": "application/json", ...(init?.headers || {}) },
  });
  if (!response.ok) {
    const body = await response.json().catch(() => null);
    throw new Error(
      body?.message || "Não foi possível concluir a solicitação.",
    );
  }
  return response.json();
}
function key() {
  return crypto.randomUUID();
}
export default function App() {
  const [products, setProducts] = useState<Product[]>([]),
    [movements, setMovements] = useState<Movement[]>([]),
    [query, setQuery] = useState(""),
    [notice, setNotice] = useState<Notice | null>(null),
    [busy, setBusy] = useState(false),
    [refresh, setRefresh] = useState(0);
  const [sku, setSku] = useState(""),
    [name, setName] = useState("");
  const [productId, setProductId] = useState(""),
    [qty, setQty] = useState(""),
    [reason, setReason] = useState("Reposição de estoque"),
    [lotCode, setLotCode] = useState(""),
    [expires, setExpires] = useState(""),
    [operation, setOperation] = useState<"IN" | "OUT">("IN");
  useEffect(() => {
    Promise.all([api<Product[]>("/products"), api<Movement[]>("/movements")])
      .then(([p, m]) => {
        setProducts(p);
        setMovements(m);
        if (!productId && p.length) setProductId(String(p[0].id));
      })
      .catch((e) => setNotice({ kind: "error", text: e.message }));
  }, [refresh]);
  const total = useMemo(
    () => products.reduce((s, p) => s + p.quantity, 0),
    [products],
  );
  const outOfStock = products.filter((p) => p.quantity === 0).length;
  const visible = products.filter((p) =>
    (p.name + " " + p.sku).toLowerCase().includes(query.toLowerCase()),
  );
  async function createProduct(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      const p = await api<Product>("/products", {
        method: "POST",
        body: JSON.stringify({ sku, name }),
      });
      setNotice({ kind: "ok", text: "Produto cadastrado." });
      setSku("");
      setName("");
      setRefresh((x) => x + 1);
      setProductId(String(p.id));
    } catch (e) {
      setNotice({ kind: "error", text: (e as Error).message });
    } finally {
      setBusy(false);
    }
  }
  async function submitMovement(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      const body =
        operation === "IN"
          ? {
              productId: Number(productId),
              lotCode,
              quantity: Number(qty),
              receivedAt: new Date().toISOString(),
              expiresOn: expires || null,
              reason,
            }
          : { productId: Number(productId), quantity: Number(qty), reason };
      const result = await api<{
        replayed: boolean;
        lots: { lotCode: string; quantity: number }[];
      }>("/movements/" + (operation === "IN" ? "in" : "out"), {
        method: "POST",
        headers: { "Idempotency-Key": key() },
        body: JSON.stringify(body),
      });
      setNotice({
        kind: "ok",
        text: result.replayed
          ? "Requisição já processada."
          : operation === "IN"
            ? "Entrada registrada."
            : "Saída registrada.",
      });
      setQty("");
      setLotCode("");
      setRefresh((x) => x + 1);
    } catch (e) {
      setNotice({ kind: "error", text: (e as Error).message });
    } finally {
      setBusy(false);
    }
  }
  return (
    <div className="app">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark">
            <Warehouse size={20} />
          </span>
          <span>
            Armazém<span className="brand-light">.io</span>
            <small>Controle de estoque</small>
          </span>
        </div>
        <div className="nav-label">Operação</div>
        <a className="nav-item active" href="#">
          <Boxes size={18} /> Visão geral
        </a>
        <a className="nav-item" href="#movements">
          <History size={18} /> Movimentações
        </a>
        <div className="sidebar-bottom">
          <div className="status-dot" /> Sistema operacional <span>API</span>
        </div>
      </aside>
      <main className="main">
        <header className="topbar">
          <div>
            <div className="eyebrow">Operações / Estoque</div>
            <h1>Visão geral</h1>
          </div>
          <button
            className="icon-button"
            title="Atualizar"
            onClick={() => setRefresh((x) => x + 1)}
          >
            <RefreshCw size={17} />
          </button>
        </header>
        {notice && (
          <div className={"notice " + notice.kind}>
            {notice.kind === "ok" ? (
              <CheckCircle2 size={17} />
            ) : (
              <AlertCircle size={17} />
            )}
            <span>{notice.text}</span>
            <button aria-label="Fechar aviso" onClick={() => setNotice(null)}>
              ×
            </button>
          </div>
        )}
        <section className="metrics">
          <article className="metric">
            <div className="metric-icon blue">
              <Boxes size={19} />
            </div>
            <div>
              <span>Unidades em estoque</span>
              <strong>{total.toLocaleString("pt-BR")}</strong>
              <small>Distribuídas em {products.length} produtos</small>
            </div>
          </article>
          <article className="metric">
            <div className="metric-icon green">
              <PackagePlus size={19} />
            </div>
            <div>
              <span>Produtos cadastrados</span>
              <strong>{products.length}</strong>
              <small>Catálogo ativo</small>
            </div>
          </article>
          <article className="metric">
            <div className="metric-icon amber">
              <PackageX size={19} />
            </div>
            <div>
              <span>Sem saldo</span>
              <strong>{outOfStock}</strong>
              <small>Produtos zerados</small>
            </div>
          </article>
        </section>
        <section className="content-grid">
          <article className="panel stock-panel">
            <div className="panel-heading">
              <div>
                <h2>Produtos</h2>
                <p>Saldo consolidado por produto</p>
              </div>
              <label className="search">
                <Search size={15} />
                <input
                  placeholder="Buscar produto"
                  value={query}
                  onChange={(e) => setQuery(e.target.value)}
                />
              </label>
            </div>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Produto</th>
                    <th>SKU</th>
                    <th className="right">Saldo</th>
                  </tr>
                </thead>
                <tbody>
                  {visible.map((p) => (
                    <tr key={p.id}>
                      <td>
                        <span className="product-avatar">
                          {p.name.slice(0, 1).toUpperCase()}
                        </span>
                        <strong>{p.name}</strong>
                      </td>
                      <td className="muted">{p.sku}</td>
                      <td className="right">
                        <strong className={p.quantity === 0 ? "negative" : ""}>
                          {p.quantity.toLocaleString("pt-BR")}
                        </strong>{" "}
                        un.
                      </td>
                    </tr>
                  ))}
                  {visible.length === 0 && (
                    <tr>
                      <td colSpan={3} className="empty">
                        {products.length
                          ? "Nenhum produto encontrado para essa busca."
                          : "Nenhum produto cadastrado. Use o formulário “Novo produto”."}
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </article>
          <article className="panel form-panel">
            <div className="panel-heading">
              <div>
                <h2>Nova movimentação</h2>
                <p>Registre entradas e saídas com rastreio</p>
              </div>
            </div>
            <div className="tabs">
              <button
                type="button"
                className={operation === "IN" ? "selected" : ""}
                onClick={() => setOperation("IN")}
              >
                <ArrowDownToLine size={15} /> Entrada
              </button>
              <button
                type="button"
                className={operation === "OUT" ? "selected" : ""}
                onClick={() => setOperation("OUT")}
              >
                <ArrowUpFromLine size={15} /> Saída
              </button>
            </div>
            <form onSubmit={submitMovement} className="form">
              <label>
                Produto
                <select
                  required
                  value={productId}
                  onChange={(e) => setProductId(e.target.value)}
                >
                  <option value="">Selecione um produto</option>
                  {products.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.name} · {p.sku}
                    </option>
                  ))}
                </select>
              </label>
              {operation === "IN" && (
                <label>
                  Código do lote
                  <input
                    required
                    value={lotCode}
                    onChange={(e) => setLotCode(e.target.value)}
                    placeholder="Ex.: LOTE-2026-01"
                  />
                </label>
              )}
              <div className="two-fields">
                <label>
                  Quantidade
                  <input
                    required
                    type="number"
                    min="1"
                    value={qty}
                    onChange={(e) => setQty(e.target.value)}
                    placeholder="0"
                  />
                </label>
                {operation === "IN" && (
                  <label>
                    Validade
                    <input
                      type="date"
                      value={expires}
                      onChange={(e) => setExpires(e.target.value)}
                    />
                  </label>
                )}
              </div>
              <label>
                Motivo
                <input
                  required
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  placeholder="Motivo da movimentação"
                />
              </label>
              {operation === "OUT" && (
                <div className="hint">
                  <PackageX size={15} /> Os lotes mais antigos saem primeiro.
                  Lotes vencidos não são usados.
                </div>
              )}
              <button className="submit" disabled={busy || !products.length}>
                {busy
                  ? "Processando..."
                  : operation === "IN"
                    ? "Registrar entrada"
                    : "Registrar saída"}
              </button>
            </form>
          </article>
        </section>
        <section className="lower-grid">
          <article className="panel history-panel" id="movements">
            <div className="panel-heading">
              <div>
                <h2>Movimentações recentes</h2>
                <p>Últimos registros do histórico</p>
              </div>
              <span className="count">{movements.length}</span>
            </div>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Tipo</th>
                    <th>Produto</th>
                    <th>Lote</th>
                    <th>Motivo</th>
                    <th>Data</th>
                    <th className="right">Qtd.</th>
                  </tr>
                </thead>
                <tbody>
                  {movements.map((m) => {
                    const p = products.find((x) => x.id === m.productId);
                    return (
                      <tr key={m.id}>
                        <td>
                          <span className={"move-type " + m.type.toLowerCase()}>
                            {m.type === "IN" ? (
                              <ArrowDownToLine size={14} />
                            ) : (
                              <ArrowUpFromLine size={14} />
                            )}{" "}
                            {m.type === "IN" ? "Entrada" : "Saída"}
                          </span>
                        </td>
                        <td>{p?.name || "Produto"}</td>
                        <td className="muted">{m.lotCode || "—"}</td>
                        <td className="muted">{m.reason}</td>
                        <td className="muted">{fmt(m.occurredAt)}</td>
                        <td className="right">
                          <strong
                            className={
                              m.type === "IN" ? "positive" : "negative"
                            }
                          >
                            {m.type === "IN" ? "+" : "−"}
                            {m.quantity}
                          </strong>
                        </td>
                      </tr>
                    );
                  })}
                  {!movements.length && (
                    <tr>
                      <td colSpan={6} className="empty">
                        Ainda não existem movimentações.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </article>
          <article className="panel catalog-panel">
            <div className="panel-heading">
              <div>
                <h2>Novo produto</h2>
                <p>Adicione um item ao catálogo</p>
              </div>
            </div>
            <form onSubmit={createProduct} className="form">
              <label>
                Nome do produto
                <input
                  required
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="Ex.: Café em grãos"
                />
              </label>
              <label>
                Código SKU
                <input
                  required
                  value={sku}
                  onChange={(e) => setSku(e.target.value)}
                  placeholder="Ex.: CAF-001"
                />
              </label>
              <button className="submit secondary" disabled={busy}>
                <PackagePlus size={16} /> Cadastrar produto
              </button>
            </form>
          </article>
        </section>
        <footer>
          Armazém.io <span>•</span> Spring Boot + PostgreSQL + React
        </footer>
      </main>
    </div>
  );
}
