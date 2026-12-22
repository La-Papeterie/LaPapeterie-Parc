#!/bin/bash
# tout.sh [--vite] : refait tous les modèles, trois Blender à la fois sur le processeur (environ 20 minutes ; 3 en brouillon).
cd "$(dirname "$0")"
bash go.sh $1 poteau poteau_bas poteau_haut icone_poteau icone_support icone_barriere canal_eau canal_eau_pente hull_1_car hull_2_car hull_0_head hull_1_head hull_2_head rail_parcours rail_station rail_depot rail_frein rail_eau rail_glisse rail_station_eau rail_depot_eau outil_inclinaison chaine_montee hull_0_car &
bash go.sh $1 seat_0 wheel_0 chassis bar_0 bar_1 support_coaster support_beton attache_rail moteur_chaine moteur_chaine_haut chaine_roue seat_1 seat_2 wheel_1 wheel_2 hull_4_car hull_5_car hull_4_head hull_5_head &
bash go.sh $1 lampion lampion_suspendu ballon_rouge ballon_jaune ballon_bleu barriere_poteau barriere_cote panneau_parc pupitre atelier_wagons guichet stand_popcorn stand_barbe_a_papa hull_3_head hull_3_car &
wait
