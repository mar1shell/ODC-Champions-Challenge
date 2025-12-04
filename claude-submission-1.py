# SCORE: 100% - 1,569,168

import sys
import math
from collections import defaultdict


def distance(p1, p2):
    return math.sqrt((p2[0]-p1[0])**2 + (p2[1]-p1[1])**2)

def point_on_segment(A, B, C):
    epsilon = 0.0000001
    return abs(distance(B, A) + distance(A, C) - distance(B, C)) < epsilon

def orientation(p1, p2, p3):
    prod = (p3[1]-p1[1]) * (p2[0]-p1[0]) - (p2[1]-p1[1]) * (p3[0]-p1[0])
    if prod < 0: return -1
    if prod > 0: return 1
    return 0

def segments_intersect(A, B, C, D):
    return (orientation(A, B, C) * orientation(A, B, D) < 0 and 
            orientation(C, D, A) * orientation(C, D, B) < 0)

class SeleniaCity:
    def __init__(self):
        self.buildings = {}  # id -> (x, y, type)
        self.landing_pads = {}  # id -> (x, y, astronaut_types)
        self.modules_by_type = defaultdict(list)  # type -> [building_ids]
        self.tubes = set()  # (id1, id2)
        self.tube_connections = defaultdict(int)  # building_id -> count
        self.pods = {}  # pod_id -> path
        self.teleporters = set()  # (entrance, exit)
        
    def can_build_tube(self, id1, id2):
        # Check connection limits
        if self.tube_connections[id1] >= 5 or self.tube_connections[id2] >= 5:
            return False
        
        # Check if tube already exists
        if (id1, id2) in self.tubes or (id2, id1) in self.tubes:
            return False
        
        p1 = self.buildings.get(id1, self.landing_pads.get(id1))[:2]
        p2 = self.buildings.get(id2, self.landing_pads.get(id2))[:2]
        
        # Check if tube passes through other buildings
        for bid, bdata in list(self.buildings.items()) + list(self.landing_pads.items()):
            if bid == id1 or bid == id2:
                continue
            if point_on_segment((bdata[0], bdata[1]), p1, p2):
                return False
        
        # Check if tube crosses existing tubes
        for tube in self.tubes:
            t1 = self.buildings.get(tube[0], self.landing_pads.get(tube[0]))[:2]
            t2 = self.buildings.get(tube[1], self.landing_pads.get(tube[1]))[:2]
            if segments_intersect(p1, p2, t1, t2):
                return False
        
        return True
    
    def tube_cost(self, id1, id2):
        p1 = self.buildings.get(id1, self.landing_pads.get(id1))[:2]
        p2 = self.buildings.get(id2, self.landing_pads.get(id2))[:2]
        dist = distance(p1, p2)
        return int(dist * 10)

# Game state
city = SeleniaCity()
month = 0

# Game loop
while True:
    resources = int(input())
    num_travel_routes = int(input())
    
    city.tubes.clear()
    city.tube_connections.clear()
    
    for i in range(num_travel_routes):
        building_id_1, building_id_2, capacity = [int(j) for j in input().split()]
        if capacity == 0:  # Teleporter
            city.teleporters.add((building_id_1, building_id_2))
        else:  # Tube
            city.tubes.add((building_id_1, building_id_2))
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
    
    actions = []
    month += 1
    
    # Strategy: Connect landing pads to their nearest modules
    if month <= 5:  # Initial building phase
        for pad_id, pad_data in city.landing_pads.items():
            astronaut_types = set(pad_data[2])
            
            for ast_type in astronaut_types:
                if ast_type not in city.modules_by_type:
                    continue
                
                # Find nearest module of this type
                pad_pos = pad_data[:2]
                best_module = None
                best_dist = float('inf')
                
                for mod_id in city.modules_by_type[ast_type]:
                    mod_pos = city.buildings[mod_id][:2]
                    dist = distance(pad_pos, mod_pos)
                    if dist < best_dist:
                        best_dist = dist
                        best_module = mod_id
                
                if best_module and city.can_build_tube(pad_id, best_module):
                    cost = city.tube_cost(pad_id, best_module)
                    if resources >= cost:
                        actions.append(f"TUBE {pad_id} {best_module}")
                        resources -= cost
                        city.tubes.add((pad_id, best_module))
                        city.tube_connections[pad_id] += 1
                        city.tube_connections[best_module] += 1
    
    # Create pods for direct connections
    pod_id = 1
    for tube in city.tubes:
        if pod_id not in city.pods and resources >= 1000:
            # Create bidirectional pod
            actions.append(f"POD {pod_id} {tube[0]} {tube[1]} {tube[0]}")
            resources -= 1000
            pod_id += 1
            if pod_id > 500:
                break
    
    # Output actions or WAIT
    if actions:
        print(";".join(actions))
    else:
        print("WAIT")
    
    print(f"Month {month}, Resources: {resources}, Tubes: {len(city.tubes)}, Pods: {len(city.pods)}", 
          file=sys.stderr, flush=True)
