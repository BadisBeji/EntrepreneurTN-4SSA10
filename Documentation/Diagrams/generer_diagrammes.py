"""Regenere les diagrammes du dossier technique dans le style des originaux (validation 1)."""
import sys
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch, FancyArrowPatch

OUT = sys.argv[1]
INK = "#1f2937"
FONT = "DejaVu Sans"
plt.rcParams["font.family"] = FONT


def box(ax, x, y, w, h, fc, ec=INK, lw=1.6, ls="-", r=0.12):
    ax.add_patch(FancyBboxPatch((x, y), w, h, boxstyle=f"round,pad=0,rounding_size={r}",
                                fc=fc, ec=ec, lw=lw, ls=ls))


def arrow(ax, p, q, color=INK, ls="-", lw=1.8, both=False):
    ax.add_patch(FancyArrowPatch(p, q, arrowstyle="<|-|>" if both else "-|>", mutation_scale=16,
                                 color=color, lw=lw, ls=ls, shrinkA=0, shrinkB=0))


# ---------------------------------------------------------------- architecture globale
def architecture():
    fig, ax = plt.subplots(figsize=(16, 9.6), dpi=150)
    ax.set_xlim(0, 16); ax.set_ylim(0, 9.6); ax.axis("off")
    ax.text(8, 9.25, "Architecture globale – EntrepreneurTN", ha="center", fontsize=21, weight="bold", color=INK)

    # client + identite
    box(ax, 0.3, 8.15, 3.6, 0.8, "#dbeafe")
    ax.text(2.1, 8.55, "Client web Angular 22\n(localhost:4200, hors Docker)", ha="center", va="center", fontsize=10.5, weight="bold")
    box(ax, 4.3, 8.15, 4.6, 0.8, "#e5e7eb")
    ax.text(6.6, 8.55, "Eureka · 8761\nannuaire (découverte des services)", ha="center", va="center", fontsize=10.5, weight="bold")
    box(ax, 9.3, 8.15, 6.4, 0.8, "#ede9fe")
    ax.text(12.5, 8.55, "Keycloak · 8180 (realm entrepreneurtn)\ncomptes, rôles, émission des jetons JWT",
            ha="center", va="center", fontsize=10.5, weight="bold")

    box(ax, 0.3, 7.0, 15.4, 0.75, "#fde68a")
    ax.text(8.0, 7.38, "API Gateway · 8888 (Spring Cloud Gateway) : point d'entrée unique, routage lb://, vérification du JWT, CORS",
            ha="center", va="center", fontsize=11.5, weight="bold")
    arrow(ax, (2.1, 8.15), (2.1, 7.75)); ax.text(2.2, 7.88, "HTTP + jeton Bearer", fontsize=8)
    arrow(ax, (6.6, 8.15), (6.6, 7.75), color="#6b7280", ls="--"); ax.text(6.7, 7.88, "résolution lb://", fontsize=8, color="#4b5563")
    arrow(ax, (12.5, 8.15), (12.5, 7.75), color="#7c3aed", ls="--")
    ax.text(12.6, 7.88, "clés publiques (JWKS)", fontsize=8, color="#7c3aed")

    # services
    ax.add_patch(FancyBboxPatch((0.15, 2.4), 15.7, 4.2, boxstyle="round,pad=0,rounding_size=0.18",
                                fc="none", ec="#6b7280", lw=1.4, ls="--"))
    ax.text(0.35, 6.33, "Microservices Spring Boot 3.5 (enregistrés dans Eureka, chacun vérifie aussi le JWT)",
            fontsize=10, color="#4b5563")
    services = [
        ("user-service", "(COMMUN) · 8087", "Inscription, connexion\nvia Keycloak, profils", "#ede9fe", "PostgreSQL · user_db"),
        ("legal-service", "8083", "Démarches légales\net suivi par projet", "#dcfce7", "MySQL · legal_db"),
        ("roadmap-service", "8082", "Projets, feuille de route\nadaptée, progression", "#dcfce7", "MySQL · roadmap_db"),
        ("finance-service", "8084", "Factures, comptabilité,\ncapital", "#dcfce7", "PostgreSQL · finance_db"),
        ("marketing-service", "8085", "Concurrents, veille,\ncampagnes", "#dcfce7", "MySQL · marketing_db"),
        ("supplier-service", "8086", "Fournisseurs et\ncommandes d'achat", "#dcfce7", "MongoDB · supplier_db"),
    ]
    w, gap, x0, y0, h = 2.3, 0.32, 0.3, 2.6, 3.4
    centers = []
    for i, (name, sub, desc, fc, db) in enumerate(services):
        x = x0 + i * (w + gap); centers.append(x + w / 2)
        box(ax, x, y0, w, h, fc)
        ax.text(x + 0.12, y0 + h - 0.32, name, fontsize=12, weight="bold")
        ax.text(x + 0.12, y0 + h - 0.62, sub, fontsize=9, color="#374151")
        ax.text(x + 0.12, y0 + h - 1.0, desc, fontsize=9.5, va="top")
        dbc = {"MySQL": "#fed7aa", "PostgreSQL": "#bfdbfe", "MongoDB": "#bbf7d0"}[db.split(" ")[0]]
        box(ax, x + 0.12, y0 + 0.15, w - 0.24, 0.6, dbc, r=0.08)
        ax.text(x + w / 2, y0 + 0.45, db, ha="center", va="center", fontsize=9.2)
        arrow(ax, (x + w / 2, 7.0), (x + w / 2, y0 + h))
    # OpenFeign : roadmap (index 2) appelle legal (1) et finance (3)
    ry = y0 + 1.35
    arrow(ax, (centers[2] - w / 2, ry), (centers[1] + w / 2, ry), color="#1d4ed8", lw=2.4)
    arrow(ax, (centers[2] + w / 2, ry), (centers[3] - w / 2, ry), color="#1d4ed8", lw=2.4)
    ax.text(centers[2], ry + 0.18, "OpenFeign", ha="center", fontsize=8.5, color="#1d4ed8", weight="bold")

    # broker
    box(ax, 0.4, 0.75, 15.2, 0.7, "#f3f4f6")
    ax.text(8, 1.1, "RabbitMQ · 5672 / 15672 : exchange topic entrepreneurtn.events (une file par service)",
            ha="center", va="center", fontsize=12, weight="bold")
    evt = "#b45309"
    flows = [(0, "UserRegistered", "down"), (1, "ProcedureCompleted", "down"), (2, "consomme · publie\nProjectDeleted", "both"),
             (3, "InvoiceIssued ·\nconsomme OrderConfirmed", "both"), (4, "CampaignLaunched", "down"), (5, "OrderConfirmed", "down")]
    for i, label, kind in flows:
        c = centers[i]
        arrow(ax, (c, y0), (c, 1.45), color=evt, ls="--", both=(kind == "both"))
        ax.text(c + 0.08, 1.95, label, fontsize=7.8, color=evt, va="center")

    # legende
    ly = 0.3
    ax.plot([0.4, 1.2], [ly, ly], color=INK, lw=1.8); ax.text(1.35, ly, "appel synchrone (HTTP / REST)", va="center", fontsize=9.5)
    ax.plot([4.6, 5.4], [ly, ly], color="#1d4ed8", lw=2.4); ax.text(5.55, ly, "appel entre services (OpenFeign + Eureka)", va="center", fontsize=9.5)
    ax.plot([9.6, 10.4], [ly, ly], color=evt, lw=1.8, ls="--"); ax.text(10.55, ly, "événement asynchrone", va="center", fontsize=9.5)
    ax.text(0.4, ly - 0.38, "OpenFeign : roadmap appelle legal (démarches) et finance (bilan) ; marketing et supplier appellent roadmap "
            "(GET /api/projects/{id}). Docker : un conteneur par moteur de base, une base par service.", fontsize=9, color="#4b5563")
    fig.savefig(f"{OUT}/01_architecture_globale.png", bbox_inches="tight", facecolor="white")
    plt.close(fig)


# ---------------------------------------------------------------- diagrammes de classes
def uml(ax, x, y, w, title, attrs, fc="#dcfce7", stereo=None, line=0.36):
    head = 0.7 if not stereo else 0.95
    h = head + 0.25 + line * len(attrs)
    box(ax, x, y - h, w, h, fc if not stereo else "white", r=0.06)
    if stereo:
        ax.text(x + w / 2, y - 0.28, f"«{stereo}»", ha="center", fontsize=9, style="italic")
    ax.text(x + w / 2, y - head + 0.3, title, ha="center", fontsize=12.5, weight="bold")
    ax.plot([x, x + w], [y - head, y - head], color=INK, lw=1.4)
    for i, a in enumerate(attrs):
        ax.text(x + 0.17, y - head - 0.3 - i * line, a, fontsize=9.6, family="DejaVu Sans Mono", va="center")
    return y - h


def classes_roadmap():
    fig, ax = plt.subplots(figsize=(15, 11.8), dpi=150)
    ax.set_xlim(0, 15); ax.set_ylim(-1.2, 10.6); ax.axis("off")
    ax.text(7.5, 10.3, "roadmap-service – diagramme de classes", ha="center", fontsize=18, weight="bold", color=INK)
    pb = uml(ax, 0.4, 9.75, 5.2, "Project", [
        "id : Long", "ownerId : String «sub Keycloak»", "name : String", "sector : String (libre)",
        "activity : String", "region : String", "projectType : ProjectType", "legalForm : LegalForm",
        "createdAt : Instant"])
    sb = uml(ax, 8.6, 9.75, 6.0, "Step", [
        "id : Long", "code : String «C_OFFRE, SO_RNE…»", "title, description : String", "domain : Domain",
        "phase : Phase", "position : int", "status : StepStatus", "refId : Long «démarche legal»",
        "details : String «liste à faire»", "authority : String", "estimatedDays : Integer", "infoUrl : String",
        "prerequisites : String «codes»", "toVerify : Boolean"])
    ax.plot([5.6, 8.6], [8.4, 8.4], color=INK, lw=1.6)
    ax.text(5.75, 8.52, "1", fontsize=12, weight="bold"); ax.text(8.35, 8.52, "*", fontsize=13, weight="bold")
    ax.text(7.1, 8.15, "feuille de route", ha="center", fontsize=9, style="italic")
    top = pb - 0.35
    uml(ax, 0.4, top, 2.5, "ProjectType", ["INDIVIDUEL", "SOCIETE", "STARTUP"], stereo="enumeration")
    uml(ax, 3.1, top, 3.3, "LegalForm", ["AUTO_ENTREPRENEUR", "ENTREPRISE_INDIVIDUELLE", "SUARL", "SARL"], stereo="enumeration")
    low = top - 2.85
    uml(ax, 0.4, low, 2.5, "Domain", ["LEGAL", "FINANCE", "MARKETING"], stereo="enumeration")
    uml(ax, 3.1, low, 2.5, "StepStatus", ["TODO", "IN_PROGRESS", "DONE"], stereo="enumeration")
    uml(ax, 5.8, low, 2.6, "Phase", ["CADRAGE", "CREATION", "OBLIGATIONS", "LANCEMENT", "CROISSANCE"], stereo="enumeration")
    eb = uml(ax, 8.6, sb - 0.5, 3.6, "ProcessedEvent", ["id : String «id événement»", "processedAt : Instant"], fc="#f3f4f6")
    ax.text(12.4, eb + 0.75, "Idempotence : un événement\nRabbitMQ déjà traité\nest ignoré.", fontsize=9, color="#374151", va="center")
    ax.text(7.5, -0.95, "ownerId et refId sont de simples identifiants : aucune clé étrangère vers les bases des autres services. "
            "La progression (DONE / total) est calculée, pas stockée.", ha="center", fontsize=9.5, color="#374151")
    fig.savefig(f"{OUT}/03_classes_roadmap-service.png", bbox_inches="tight", facecolor="white")
    plt.close(fig)


def classes_user():
    fig, ax = plt.subplots(figsize=(13, 6.6), dpi=150)
    ax.set_xlim(0, 13); ax.set_ylim(0, 6.6); ax.axis("off")
    ax.text(6.5, 6.3, "user-service (commun) – diagramme de classes", ha="center", fontsize=18, weight="bold", color=INK)
    kb = uml(ax, 0.4, 5.7, 5.4, "Compte Keycloak", [
        "id : UUID «sub du JWT»", "username, email : String", "firstName, lastName : String",
        "password : haché par Keycloak", "realm roles : Role"], fc="#ede9fe")
    ax.text(3.1, kb - 0.3, "géré par Keycloak (API d'administration), jamais stocké par user-service",
            ha="center", fontsize=9, style="italic", color="#4b5563")
    ub = uml(ax, 7.2, 5.7, 5.4, "UserProfile", [
        "userId : String «= sub, clé primaire»", "phone : String", "company : String", "region : String",
        "bio : String", "updatedAt : Instant"], fc="#dbeafe")
    ax.text(9.9, ub - 0.3, "PostgreSQL user_db · migration Flyway V1", ha="center", fontsize=9, style="italic", color="#4b5563")
    ax.plot([5.8, 7.2], [4.75, 4.75], color=INK, lw=1.6, ls="--")
    ax.text(5.95, 4.87, "1", fontsize=12, weight="bold"); ax.text(6.75, 4.87, "0..1", fontsize=11, weight="bold")
    uml(ax, 0.4, kb - 0.75, 3.2, "Role", ["ENTREPRENEUR", "ADMIN"], stereo="enumeration")
    ax.text(8.6, 0.6, "Le mot de passe ne passe jamais par la base de user-service :\nKeycloak le vérifie et émet les jetons.",
            ha="center", fontsize=9.5, color="#374151")
    fig.savefig(f"{OUT}/02_classes_user-service.png", bbox_inches="tight", facecolor="white")
    plt.close(fig)


architecture(); classes_roadmap(); classes_user()
print("ok")
