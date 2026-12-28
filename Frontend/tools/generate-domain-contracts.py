"""Regenerate the colleague stubs from their current OpenAPI contracts (Python + PyYAML)."""
import json
from pathlib import Path
import re
import yaml

ROOT = Path(__file__).resolve().parents[2]
DOMAINS = {
    'legal': ('legal-service', 'Legal', 'Juridique', '01_legal_Yakine.md', [
        ('get', '/api/procedures', 'listProcedures', None),
        ('post', '/api/procedures', 'createProcedure', None),
        ('get', '/api/procedures/{id}', 'getProcedure', 'procedureId'),
        ('post', '/api/trackings', 'createTracking', None),
        ('patch', '/api/trackings/{id}/status', 'updateTrackingStatus', 'trackingId'),
    ]),
    'finance': ('finance-service', 'Finance', 'Finance', '02_finance_Mohammed.md', [
        ('post', '/api/invoices', 'createInvoice', None),
        ('get', '/api/invoices/{id}', 'getInvoice', 'invoiceId'),
        ('get', '/api/projects/{id}/invoices', 'listInvoices', 'projectId'),
        ('patch', '/api/invoices/{id}/status', 'updateInvoiceStatus', 'invoiceId'),
        ('post', '/api/transactions', 'createTransaction', None),
        ('get', '/api/projects/{id}/transactions', 'listTransactions', 'projectId'),
        ('get', '/api/projects/{id}/summary', 'getSummary', 'projectId'),
        ('post', '/api/capital-contributions', 'createCapitalContribution', None),
        ('get', '/api/projects/{id}/capital', 'listCapitalContributions', 'projectId'),
    ]),
    'marketing': ('marketing-service', 'Marketing', 'Marketing', '03_marketing_Ilyes.md', [
        ('post', '/api/competitors', 'createCompetitor', None),
        ('get', '/api/projects/{id}/competitors', 'listCompetitors', 'projectId'),
        ('post', '/api/competitors/{id}/watch-entries', 'addWatchEntry', 'competitorId'),
        ('get', '/api/competitors/{id}/watch-entries', 'listWatchEntries', 'competitorId'),
        ('post', '/api/campaigns', 'createCampaign', None),
        ('get', '/api/projects/{id}/campaigns', 'listCampaigns', 'projectId'),
        ('patch', '/api/campaigns/{id}/status', 'updateCampaignStatus', 'campaignId'),
    ]),
    'suppliers': ('supplier-service', 'Suppliers', 'Fournisseurs', '04_supplier_Khaled.md', [
        ('post', '/api/suppliers', 'createSupplier', None),
        ('get', '/api/suppliers/{id}', 'getSupplier', 'supplierId'),
        ('get', '/api/projects/{id}/suppliers', 'listSuppliers', 'projectId'),
        ('post', '/api/purchase-orders', 'createOrder', None),
        ('get', '/api/purchase-orders/{id}', 'getOrder', 'orderId'),
        ('patch', '/api/purchase-orders/{id}/status', 'updateOrderStatus', 'orderId'),
    ]),
    'funding': ('funding-service', 'Funding', 'Funding', '05_funding_Abdelkader.md', [
        ('get', '/api/funding-programs', 'listPrograms', None),
        ('post', '/api/funding-programs', 'createProgram', None),
        ('get', '/api/funding-programs/{id}', 'getProgram', 'programId'),
        ('get', '/api/projects/{id}/funding-eligibility', 'getEligibility', 'projectId'),
        ('post', '/api/funding-applications', 'createApplication', None),
        ('get', '/api/funding-applications/{id}', 'getApplication', 'applicationId'),
        ('get', '/api/projects/{id}/funding-applications', 'listApplications', 'projectId'),
        ('patch', '/api/funding-applications/{id}/status', 'updateApplicationStatus', 'applicationId'),
    ]),
}


def ts(schema):
    if not schema:
        return 'unknown'
    if '$ref' in schema:
        result = schema['$ref'].split('/')[-1]
    elif 'enum' in schema:
        result = ' | '.join(json.dumps(value, ensure_ascii=False) for value in schema['enum'])
    elif 'allOf' in schema:
        result = ' & '.join('(' + ts(value) + ')' for value in schema['allOf'])
    elif 'oneOf' in schema or 'anyOf' in schema:
        result = ' | '.join('(' + ts(value) + ')' for value in schema.get('oneOf', schema.get('anyOf', [])))
    elif schema.get('type') == 'array':
        result = 'Array<' + ts(schema.get('items')) + '>'
    elif schema.get('type') == 'object' or 'properties' in schema:
        required = schema.get('required', [])
        props = [json.dumps(key) + ('' if key in required else '?') + ': ' + ts(value) + ';' for key, value in schema.get('properties', {}).items()]
        if props:
            result = '{ ' + ' '.join(props) + ' }'
        else:
            additional = schema.get('additionalProperties', {})
            result = 'Record<string, ' + (ts(additional) if isinstance(additional, dict) and additional else 'unknown') + '>'
    else:
        result = {'integer': 'number', 'number': 'number', 'boolean': 'boolean', 'string': 'string'}.get(schema.get('type'), 'unknown')
    return result + (' | null' if schema.get('nullable') else '')


def generate():
    for folder, (service, name, label, plan, operations) in DOMAINS.items():
        contract = yaml.safe_load((ROOT / 'Backend' / service / 'openapi.yaml').read_text(encoding='utf-8'))
        target = ROOT / 'Frontend/src/app/features' / folder
        (target / 'data').mkdir(parents=True, exist_ok=True)
        schemas = contract['components']['schemas']
        types = '// Generated from Backend/' + service + '/openapi.yaml. Regenerate with tools/generate-domain-contracts.py.\n'
        types += '\n'.join('export type ' + key + ' = ' + ts(schema) + ';' for key, schema in schemas.items()) + '\n'
        (target / 'data' / (folder + '.types.ts')).write_text(types, encoding='utf-8')
        api = "import { inject, Injectable } from '@angular/core';\nimport { Observable, throwError } from 'rxjs';\nimport { API_BASE_URL } from '../../../core/config/api-base-url';\nimport type * as Types from './" + folder + ".types';\n\n@Injectable({ providedIn: 'root' })\nexport class " + name + "Api {\n  private readonly base = inject(API_BASE_URL);\n"
        endpoint_rows = []
        for verb, path, method, path_name in operations:
            operation = contract['paths'][path][verb]
            parameters = contract['paths'][path].get('parameters', []) + operation.get('parameters', [])
            signature = []
            url = path
            path_params = [param for param in parameters if param['in'] == 'path']
            for param in path_params:
                param_name = path_name or param['name']
                signature.append(param_name + ': ' + ts(param['schema']))
                url = url.replace('{' + param['name'] + '}', '${encodeURIComponent(' + param_name + ')}')
            request_schema = operation.get('requestBody', {}).get('content', {}).get('application/json', {}).get('schema')
            if request_schema:
                signature.append('body: ' + qualify(ts(request_schema), schemas))
            query = [param for param in parameters if param['in'] == 'query']
            if query:
                query_type = '{ ' + ' '.join(param['name'] + ('' if param.get('required') else '?') + ': ' + ts(param['schema']) + ';' for param in query) + ' }'
                signature.append('query' + ('' if any(param.get('required') for param in query) else '?') + ': ' + qualify(query_type, schemas))
            successes = [response for code, response in operation['responses'].items() if str(code).startswith('2')]
            response_schema = successes[0].get('content', {}).get('application/json', {}).get('schema')
            response_type = qualify(ts(response_schema), schemas) if response_schema else 'void'
            api += f"\n  {method}({', '.join(signature)}): Observable<{response_type}> {{\n    return this.pending('{verb.upper()}', \u0060{url}\u0060, " + ('body' if request_schema else 'undefined') + ', ' + ('query' if query else 'undefined') + ");\n  }\n"
            endpoint_rows.append(f'| `{method}` | `{verb.upper()} {path}` |')
        api += "\n  // TODO: implement the HTTP request here when this domain's screens are built.\n  private pending<T>(method: string, path: string, _body?: unknown, _query?: object): Observable<T> {\n    const url = this.base + path;\n    return throwError(() => new Error('À implémenter : ' + method + ' ' + url));\n  }\n}\n"
        (target / 'data' / (folder + '.api.ts')).write_text(api, encoding='utf-8')
        (target / (folder + '.page.ts')).write_text("import { Component } from '@angular/core';\nimport { PageHeader } from '../../shared/page-header';\nimport { EmptyState } from '../../shared/empty-state';\n@Component({ selector: 'app-" + folder + "-page', imports: [PageHeader, EmptyState], template: '<app-page-header title=\"" + label + "\" [headingLevel]=\"2\" /><app-empty-state title=\"" + label + "\" description=\"Cette section sera disponible prochainement.\" />' })\nexport class " + name + "Page {}\n", encoding='utf-8')
        (target / (folder + '.routes.ts')).write_text("import { Routes } from '@angular/router';\nexport const " + folder.upper() + "_ROUTES: Routes = [{ path: '', title: '" + label + " · EntrepreneurTN', loadComponent: () => import('./" + folder + ".page').then(module => module." + name + "Page) }];\n", encoding='utf-8')
        instructions = f'''# {label}

Ce dossier est le point d'entrée frontend de **{service}**. Lire le [plan de la personne](../../../../../Documentation/Plan-equipe/{plan}).

La route est intégrée au projet. Son onglet est désactivé visuellement tant que cette page reste un squelette. Quand les écrans sont prêts, remplacer la page et activer le lien dans `../projects/project-shell.html`.

## API et types

Les types sont issus du contrat OpenAPI courant ; les champs facultatifs et valeurs nulles sont conservés. Les méthodes du service API sont des TODO explicites et ne font aucun appel réseau. Implémenter la méthode privée `pending` avec HttpClient (ou remplacer les corps) en gardant les types, l'URL de base injectée et les paramètres de projet.

| Méthode | Endpoint |
|---|---|
''' + '\n'.join(endpoint_rows) + f'''

Le navigateur appelle exclusivement `apiBaseUrl` (Gateway 8888). Garder les identifiants de projet dans les emplacements prévus par le contrat. Ne pas inventer une route de liste absente du contrat ; discuter toute extension avec le responsable du service.

## Écrans et états

Les écrans attendus et règles métier sont dans le plan lié plus haut. Chaque écran traite chargement, liste vide, erreur avec reprise, validation et réussite. La coquille gère le token et son renouvellement ; ne pas créer une deuxième authentification.

## Exemple complet à reprendre

La [liste des projets](../projects/projects.page.ts) et son [template](../projects/projects.page.html) montrent chargement, recherche, état vide et erreur. Le [formulaire de création](../projects/create-project.page.ts) et son [template](../projects/create-project.page.html) montrent Reactive Forms, validation, état d'envoi, gestion d'erreur et notification. Utiliser les composants partagés et `@ui/button`, `@ui/input`, `@ui/label`.

Après toute modification : `npm run lint` et `npm run build`, puis vérifier l'écran à la main. Les sources backend des autres membres restent hors de ce dossier.

Régénération des types et squelettes : `python tools/generate-domain-contracts.py` depuis Frontend, avec PyYAML installé. Attention : cette commande remplace les squelettes ; ne plus l'utiliser après leur implémentation sans préserver vos changements.
'''
        (target / 'README.md').write_text(instructions, encoding='utf-8')
        expected = {(verb, path) for path, verbs in contract['paths'].items() for verb in verbs if verb in ['get','post','put','patch','delete']}
        assert expected == {(verb,path) for verb,path,_,_ in operations}, f'Missing operations in {service}'
        print(f'{folder}: {len(schemas)} schemas, {len(operations)} operations')


def qualify(value, schemas):
    for schema in sorted(schemas, key=len, reverse=True):
        value = re.sub(r'(?<![\w.])' + re.escape(schema) + r'\b', 'Types.' + schema, value)
    return value


if __name__ == '__main__':
    generate()
