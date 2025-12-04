# SCORE: 100% - 3.5M

import sys
import math
from collections import defaultdict, deque
import heapq



def distance(p1, p2):
    return math.sqrt((p2[0]-p1[0])**2 + (p2[1]-p1[1])**2)

def point_on_segment(A, B, C):
    epsilon = 0.0001
    return abs(distance(B, A) + distance(A, C) - distance(B, C)) < epsilon

def orientation(p1, p2, p3):
    val = (p2[1] - p1[1]) * (p3[0] - p2[0]) - (p2[0] - p1[0]) * (p3[1] - p2[1])
    if abs(val) < 1e-9: return 0
    return 1 if val > 0 else -1

def segments_intersect(p1, q1, p2, q2):
    o1 = orientation(p1, q1, p2)
    o2 = orientation(p1, q1, q2)
    o3 = orientation(p2, q2, p1)
    o4 = orientation(p2, q2, q1)
    
    if o1 != o2 and o3 != o4:
        return True
    return False

class SeleniaCity:
    def __init__(self):
        self.buildings = {}  # id -> (x, y, type)
        self.landing_pads = {}  # id -> (x, y, [astronaut_types])
        self.modules_by_type = defaultdict(list)
        self.tubes = {}  # (id1, id2) -> capacity
        self.tube_connections = defaultdict(int)
        self.pods = {}  # pod_id -> path
        self.teleporters = set()
        self.pod_id_counter = 1
        self.month = 0
        
    def floyd_warshall(self):
        """Compute shortest paths (in hops) between all buildings"""
        all_ids = list(set(self.buildings.keys()) | set(self.landing_pads.keys()))
        max_id = max(all_ids) if all_ids else 0
        
        # Initialize distance matrix
        dist = [[9999] * (max_id + 1) for _ in range(max_id + 1)]
        for i in range(max_id + 1):
            dist[i][i] = 0
        
        # Add edges from tubes (weight 1)
        for (u, v), cap in self.tubes.items():
            dist[u][v] = min(dist[u][v], 1)
            dist[v][u] = min(dist[v][u], 1)
        
        # Add edges from teleporters (weight 0 for distance calculation)
        for (u, v) in self.teleporters:
            dist[u][v] = min(dist[u][v], 0)
            dist[v][u] = min(dist[v][u], 0)
        
        # Floyd-Warshall
        for k in range(max_id + 1):
            for i in range(max_id + 1):
                for j in range(max_id + 1):
                    if dist[i][k] + dist[k][j] < dist[i][j]:
                        dist[i][j] = dist[i][k] + dist[k][j]
        
        return dist
    
    def get_position(self, bid):
        if bid in self.buildings:
            return self.buildings[bid][:2]
        return self.landing_pads[bid][:2]
    
    def tube_cost(self, id1, id2):
        p1 = self.get_position(id1)
        p2 = self.get_position(id2)
        dist = distance(p1, p2)
        return int(dist * 10)
    
    def can_build_tube(self, id1, id2):
        # Check connection limits
        if self.tube_connections[id1] >= 5 or self.tube_connections[id2] >= 5:
            return False
        
        # Check if tube already exists
        if (id1, id2) in self.tubes or (id2, id1) in self.tubes:
            return False
        
        p1 = self.get_position(id1)
        p2 = self.get_position(id2)
        
        # Check if tube passes through other buildings
        for bid in list(self.buildings.keys()) + list(self.landing_pads.keys()):
            if bid == id1 or bid == id2:
                continue
            bp = self.get_position(bid)
            if point_on_segment(bp, p1, p2):
                return False
        
        # Check if tube crosses existing tubes
        for (t1, t2) in self.tubes.keys():
            if t1 in (id1, id2) or t2 in (id1, id2):
                continue
            tp1 = self.get_position(t1)
            tp2 = self.get_position(t2)
            if segments_intersect(p1, p2, tp1, tp2):
                return False
        
        return True
    
    def has_pod_on_route(self, id1, id2):
        """Check if any pod services this route in both directions"""
        for path in self.pods.values():
            for i in range(len(path) - 1):
                if (path[i] == id1 and path[i+1] == id2) or (path[i] == id2 and path[i+1] == id1):
                    return True
        return False

# Game state
city = SeleniaCity()

# Game loop
while True:
    resources = int(input())
    num_travel_routes = int(input())
    
    city.tubes.clear()
    city.tube_connections.clear()
    city.teleporters.clear()
    
    for i in range(num_travel_routes):
        building_id_1, building_id_2, capacity = [int(j) for j in input().split()]
        if capacity == 0:  # Teleporter
            city.teleporters.add((building_id_1, building_id_2))
        else:  # Tube
            city.tubes[(building_id_1, building_id_2)] = capacity
            city.tube_connections[building_id_1] += 1
            city.tube_connections[building_id_2] += 1
    
    num_pods = int(input())
    city.pods.clear()
    for i in range(num_pods):
        pod_data = [int(j) for j in input().split()]
        pod_id = pod_data[0]
        num_stops = pod_data[1]
        path = pod_data[2:2+num_stops]
        city.pods[pod_id] = path
        city.pod_id_counter = max(city.pod_id_counter, pod_id + 1)
    
    num_new_buildings = int(input())
    for i in range(num_new_buildings):
        data = [int(j) for j in input().split()]
        
        if data[0] == 0:  # Landing pad
            pad_id = data[1]
            x, y = data[2], data[3]
            num_astronauts = data[4]
            astronaut_types = data[5:5+num_astronauts]
            city.landing_pads[pad_id] = (x, y, astronaut_types)
        else:  # Module
            module_type = data[0]
            building_id = data[1]
            x, y = data[2], data[3]
            city.buildings[building_id] = (x, y, module_type)
            city.modules_by_type[module_type].append(building_id)
    
    city.month += 1
    actions = []
    
    # Compute current network connectivity
    dist_matrix = city.floyd_warshall()
    
    # === STRATEGY: Weighted Desire-Based Building ===
    class Desire:
        def __init__(self, pad_id, mod_id, astro_type, count, distance, cost, hops):
            self.pad_id = pad_id
            self.mod_id = mod_id
            self.astro_type = astro_type
            self.count = count
            self.distance = distance
            self.cost = cost
            self.hops = hops
            
            # Score calculation (higher = more important)
            # Base value: potential points from these astronauts
            base_value = count * 100
            
            # If disconnected (hops >= 9999), very high priority
            if hops >= 9999:
                self.score = base_value * 10 - cost
            # If connected but indirect (hops > 1), medium priority
            elif hops > 1:
                # Reward shortcuts that save multiple hops
                hop_savings = (hops - 1) * count * 10
                self.score = base_value + hop_savings - cost
            # If direct connection (hops == 1), low priority (only for capacity)
            else:
                self.score = count * 5
        
        def __lt__(self, other):
            return self.score > other.score  # Descending order
    
    desires = []
    
    # Calculate desires for each pad-module pair
    for pad_id, pad_data in city.landing_pads.items():
        astronaut_types = pad_data[2]
        type_counts = defaultdict(int)
        for at in astronaut_types:
            type_counts[at] += 1
        
        for astro_type, count in type_counts.items():
            if astro_type not in city.modules_by_type:
                continue
            
            for mod_id in city.modules_by_type[astro_type]:
                pad_pos = city.get_position(pad_id)
                mod_pos = city.get_position(mod_id)
                dist = distance(pad_pos, mod_pos)
                cost = int(dist * 10)
                
                max_id = max(pad_id, mod_id)
                hops = dist_matrix[pad_id][mod_id] if pad_id < len(dist_matrix) and mod_id < len(dist_matrix[pad_id]) else 9999
                
                desire = Desire(pad_id, mod_id, astro_type, count, dist, cost, hops)
                desires.append(desire)
    
    # Sort desires by score
    desires.sort()
    
    # Process desires
    for desire in desires:
        if resources < desire.cost:
            continue
        
        # Check if route exists
        route_exists = (desire.pad_id, desire.mod_id) in city.tubes or (desire.mod_id, desire.pad_id) in city.tubes
        
        if not route_exists:
            # Try to build tube
            if city.can_build_tube(desire.pad_id, desire.mod_id):
                actions.append(f"TUBE {desire.pad_id} {desire.mod_id}")
                resources -= desire.cost
                city.tubes[(desire.pad_id, desire.mod_id)] = 1
                city.tube_connections[desire.pad_id] += 1
                city.tube_connections[desire.mod_id] += 1
                
                # Immediately create pod on new tube
                if resources >= 1000 and city.pod_id_counter <= 500:
                    actions.append(f"POD {city.pod_id_counter} {desire.pad_id} {desire.mod_id} {desire.pad_id}")
                    resources -= 1000
                    city.pods[city.pod_id_counter] = [desire.pad_id, desire.mod_id, desire.pad_id]
                    city.pod_id_counter += 1
        else:
            # Route exists - check if we need capacity upgrade or more pods
            key = (desire.pad_id, desire.mod_id) if (desire.pad_id, desire.mod_id) in city.tubes else (desire.mod_id, desire.pad_id)
            current_capacity = city.tubes[key]
            
            # Upgrade if high traffic and low capacity
            if desire.count > current_capacity * 10 and current_capacity < 5:
                upgrade_cost = desire.cost * (current_capacity + 1)
                if resources >= upgrade_cost:
                    actions.append(f"UPGRADE {desire.pad_id} {desire.mod_id}")
                    resources -= upgrade_cost
                    city.tubes[key] = current_capacity + 1
            
            # Add pod if route lacks bidirectional coverage
            if not city.has_pod_on_route(desire.pad_id, desire.mod_id) and resources >= 1000 and city.pod_id_counter <= 500:
                actions.append(f"POD {city.pod_id_counter} {desire.pad_id} {desire.mod_id} {desire.pad_id}")
                resources -= 1000
                city.pods[city.pod_id_counter] = [desire.pad_id, desire.mod_id, desire.pad_id]
                city.pod_id_counter += 1
    
    # === LATE GAME: Build teleporters for long-distance high-traffic routes ===
    if city.month >= 5 and resources >= 5000:
        teleporter_candidates = []
        
        for desire in desires[:10]:  # Top 10 desires
            if desire.distance > 50 and desire.count > 20:  # Long distance, high traffic
                # Check if teleporter would help
                if not any((desire.pad_id, desire.mod_id) == tp or (desire.mod_id, desire.pad_id) == tp for tp in city.teleporters):
                    teleporter_candidates.append((desire, desire.count * 50 - 5000))
        
        teleporter_candidates.sort(key=lambda x: x[1], reverse=True)
        
        if teleporter_candidates and teleporter_candidates[0][1] > 0 and resources >= 5000:
            desire = teleporter_candidates[0][0]
            actions.append(f"TELEPORT {desire.pad_id} {desire.mod_id}")
            resources -= 5000
            city.teleporters.add((desire.pad_id, desire.mod_id))
    
    # === HUB STRATEGY: Create intermediate hubs for better connectivity ===
    if city.month <= 3 and len(city.modules_by_type) > 5 and resources > 10000:
        # Find central location
        all_positions = [city.get_position(bid) for bid in list(city.buildings.keys()) + list(city.landing_pads.keys())]
        if all_positions:
            center_x = sum(p[0] for p in all_positions) / len(all_positions)
            center_y = sum(p[1] for p in all_positions) / len(all_positions)
            
            # Find building closest to center
            hub_id = None
            min_dist = float('inf')
            for bid in city.buildings.keys():
                pos = city.get_position(bid)
                d = distance(pos, (center_x, center_y))
                if d < min_dist:
                    min_dist = d
                    hub_id = bid
            
            # Connect pads to hub
            if hub_id and city.tube_connections[hub_id] < 5:
                for pad_id in list(city.landing_pads.keys())[:3]:  # Connect first 3 pads
                    if city.tube_connections[pad_id] < 5 and city.can_build_tube(pad_id, hub_id):
                        cost = city.tube_cost(pad_id, hub_id)
                        if resources >= cost:
                            actions.append(f"TUBE {pad_id} {hub_id}")
                            resources -= cost
                            city.tubes[(pad_id, hub_id)] = 1
                            city.tube_connections[pad_id] += 1
                            city.tube_connections[hub_id] += 1
    
    # Output
    if actions:
        print(";".join(actions))
    else:
        print("WAIT")
    
    print(f"M{city.month} R:{resources} T:{len(city.tubes)} P:{len(city.pods)} TP:{len(city.teleporters)}", 
          file=sys.stderr, flush=True)