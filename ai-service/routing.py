import math

try:
    from ortools.constraint_solver import pywrapcp, routing_enums_pb2
    HAVE_ORTOOLS = True
except ImportError:
    HAVE_ORTOOLS = False


def haversine_km(lat1, lon1, lat2, lon2):
    r = 6371.0
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dphi = p2 - p1
    dl = math.radians(lon2 - lon1)
    a = math.sin(dphi / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * r * math.asin(math.sqrt(a))


def risk_factor(lat, lon, zones):
    worst = 0.0
    for z in zones:
        if haversine_km(lat, lon, z["lat"], z["lon"]) <= z["radius_km"]:
            worst = max(worst, z["weight"])
    return 1.0 + worst


def plan(payload: dict) -> dict:
    depots = payload["depots"]
    nodes = payload["nodes"]
    zones = payload.get("risk_zones", [])
    if not nodes:
        return {"solver": "none", "routes": [], "dropped": []}
    if HAVE_ORTOOLS:
        return plan_ortools(depots, nodes, zones)
    return plan_greedy(depots, nodes, zones)


def plan_ortools(depots, nodes, zones):
    # вершини: склади, потім підрозділи
    points = [(d["lat"], d["lon"]) for d in depots] + [(n["lat"], n["lon"]) for n in nodes]
    n_dep = len(depots)
    # машини на кожен склад
    starts, capacities, vehicle_depot = [], [], []
    for i, d in enumerate(depots):
        for _ in range(d["vehicles"]):
            starts.append(i)
            capacities.append(d["capacity"])
            vehicle_depot.append(d["id"])
    manager = pywrapcp.RoutingIndexManager(len(points), len(starts), starts, starts)
    routing = pywrapcp.RoutingModel(manager)

    def dist_m(a, b):
        km = haversine_km(points[a][0], points[a][1], points[b][0], points[b][1])
        km *= risk_factor(points[b][0], points[b][1], zones)      
        return int(km * 1000)

    transit = routing.RegisterTransitCallback(lambda i, j: dist_m(manager.IndexToNode(i), manager.IndexToNode(j)))
    routing.SetArcCostEvaluatorOfAllVehicles(transit)

    demands = [0] * n_dep + [n["demand"] for n in nodes]
    demand_cb = routing.RegisterUnaryTransitCallback(lambda i: demands[manager.IndexToNode(i)])
    routing.AddDimensionWithVehicleCapacity(demand_cb, 0, capacities, True, "Capacity")

    for k, n in enumerate(nodes):
        penalty = int(500_000 + 5_000_000 * n["priority"])
        routing.AddDisjunction([manager.NodeToIndex(n_dep + k)], penalty)

    params = pywrapcp.DefaultRoutingSearchParameters()
    params.first_solution_strategy = routing_enums_pb2.FirstSolutionStrategy.PATH_CHEAPEST_ARC
    params.local_search_metaheuristic = routing_enums_pb2.LocalSearchMetaheuristic.GUIDED_LOCAL_SEARCH
    params.time_limit.seconds = 5
    solution = routing.SolveWithParameters(params)
    if solution is None:
        return {"solver": "ortools", "routes": [], "dropped": [n["unit_id"] for n in nodes]}

    routes, served = [], set()
    for v in range(len(starts)):
        index = routing.Start(v)
        stops, load, km = [], 0, 0.0
        prev = manager.IndexToNode(index)
        while not routing.IsEnd(index):
            index = solution.Value(routing.NextVar(index))
            node = manager.IndexToNode(index)
            km += haversine_km(points[prev][0], points[prev][1], points[node][0], points[node][1])
            prev = node
            if node >= n_dep and not routing.IsEnd(index):
                n = nodes[node - n_dep]
                stops.append({"unit_id": n["unit_id"], "load": n["demand"]})
                load += n["demand"]
                served.add(n["unit_id"])
        if stops:
            routes.append({"depot_id": vehicle_depot[v], "stops": stops, "load": load, "distance_km": round(km, 1)})
    dropped = [n["unit_id"] for n in nodes if n["unit_id"] not in served]
    return {"solver": "ortools", "routes": routes, "dropped": dropped}


def path_cost(depot, stops, zones):
    pts = [(depot["lat"], depot["lon"])] + [(s["lat"], s["lon"]) for s in stops] + [(depot["lat"], depot["lon"])]
    total = 0.0
    for a, b in zip(pts, pts[1:]):
        total += haversine_km(a[0], a[1], b[0], b[1]) * risk_factor(b[0], b[1], zones)
    return total


def two_opt(depot, stops, zones):
    # розвертаємо ділянку
    best = list(stops)
    improved = True
    while improved:
        improved = False
        for i in range(len(best) - 1):
            for j in range(i + 1, len(best)):
                trial = best[:i] + best[i:j + 1][::-1] + best[j + 1:]
                if path_cost(depot, trial, zones) < path_cost(depot, best, zones) - 1e-9:
                    best, improved = trial, True
    return best


def plan_greedy(depots, nodes, zones, improve=True):
    #  варіант без OR-Tools
    vehicles = [{"depot": d, "stops": [], "load": 0} for d in depots for _ in range(d["vehicles"])]
    dropped = []
    for n in sorted(nodes, key=lambda n: -n["priority"]):
        best = None
        for v in vehicles:
            if v["load"] + n["demand"] > v["depot"]["capacity"]:
                continue
            base = path_cost(v["depot"], v["stops"], zones) if v["stops"] else 0.0
            for pos in range(len(v["stops"]) + 1):
                trial = v["stops"][:pos] + [n] + v["stops"][pos:]
                extra = path_cost(v["depot"], trial, zones) - base
                if best is None or extra < best[0]:
                    best = (extra, v, pos)
        if best is None:
            dropped.append(n["unit_id"])
        else:
            best[1]["stops"].insert(best[2], n)
            best[1]["load"] += n["demand"]

    routes = []
    for v in vehicles:
        if not v["stops"]:
            continue
        d = v["depot"]
        stops = two_opt(d, v["stops"], zones) if improve and len(v["stops"]) > 2 else v["stops"]
        pts = [(d["lat"], d["lon"])] + [(s["lat"], s["lon"]) for s in stops] + [(d["lat"], d["lon"])]
        km = sum(haversine_km(a[0], a[1], b[0], b[1]) for a, b in zip(pts, pts[1:]))
        routes.append({"depot_id": d["id"], "stops": [{"unit_id": s["unit_id"], "load": s["demand"]} for s in stops],
                       "load": v["load"], "distance_km": round(km, 1)})
    return {"solver": "greedy", "routes": routes, "dropped": dropped}
